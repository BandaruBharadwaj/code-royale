// Sends small Java programs to Judge0 and checks that each gets the right verdict.
//   node --env-file=infra/.env infra/judge0/trial.mjs
const BASE = process.env.JUDGE0_URL ?? 'http://127.0.0.1:2358'
const LANGUAGE = Number(process.env.JUDGE0_LANGUAGE ?? 1021)
const HEADERS = { 'Content-Type': 'application/json', 'X-Auth-Token': process.env.JUDGE0_TOKEN ?? '' }

const main = (body, imports = '') =>
  `${imports}\npublic class Main { public static void main(String[] args) throws Exception { ${body} } }`

const PROGRAMS = [
  {
    name: 'correct answer, using Java 21',
    code: `import java.util.*;
      public class Main {
        record Pair(int a, int b) {}
        public static void main(String[] args) {
          var in = new Scanner(System.in);
          Object pair = new Pair(in.nextInt(), in.nextInt());
          System.out.println(switch (pair) { case Pair(int a, int b) -> a + b; default -> 0; });
        }
      }`,
    stdin: '20 22',
    expect: (r) => r.status.description === 'Accepted' && r.stdout === '42\n',
  },
  {
    name: 'wrong answer is returned as printed',
    code: main('System.out.println(41);'),
    expect: (r) => r.status.description === 'Accepted' && r.stdout === '41\n',
  },
  {
    name: 'letters outside English survive',
    code: main('System.out.println("é ₹ 你好");'),
    expect: (r) => r.stdout === 'é ₹ 你好\n',
  },
  {
    name: 'code that does not compile',
    code: main('int x = "text";'),
    expect: (r) => r.status.description === 'Compilation Error' && r.compile_output.includes('incompatible types'),
  },
  {
    name: 'crash with an exception',
    code: main('int[] a = new int[1]; System.out.println(a[5]);'),
    expect: (r) => r.status.description.startsWith('Runtime Error') && r.stderr.includes('ArrayIndexOutOfBounds'),
  },
  {
    name: 'endless loop is stopped',
    code: main('while (true) {}'),
    expect: (r) => r.status.description === 'Time Limit Exceeded' && r.time >= 2.9 && r.time < 5,
  },
  {
    name: 'using too much memory is stopped',
    code: main('var all = new ArrayList<long[]>(); while (true) all.add(new long[1_000_000]);', 'import java.util.*;'),
    expect: (r) => r.status.description.startsWith('Runtime Error') && r.stderr.includes('OutOfMemoryError'),
  },
  {
    name: 'no access to the internet',
    code: main('new java.net.Socket("1.1.1.1", 443); System.out.println("CONNECTED");'),
    expect: (r) => !r.stdout.includes('CONNECTED') && /Network is unreachable|SocketException/.test(r.stderr),
  },
  {
    name: 'cannot see our passwords or token',
    code: main('System.out.println(System.getenv());'),
    expect: (r) => r.status.description === 'Accepted' && !/PASSWORD|TOKEN|REDIS|POSTGRES/.test(r.stdout),
  },
  {
    name: "cannot read Judge0's own files or other programs",
    code: main(
      'for (String path : new String[] {"/api/environment", "/api/db", "/var/local/lib/isolate", "/root"}) System.out.println(path + " " + new java.io.File(path).exists()); System.out.println("processes " + ProcessHandle.allProcesses().count());',
    ),
    expect: (r) => r.status.description === 'Accepted' && !r.stdout.includes('true') && Number(r.stdout.match(/processes (\d+)/)[1]) < 10,
  },
  {
    name: 'starting thousands of threads is stopped',
    code: main(
      'int n = 0; try { while (n < 5000) { var t = new Thread(() -> { try { Thread.sleep(60000); } catch (Exception e) {} }); t.setDaemon(true); t.start(); n++; } } catch (Throwable e) {} System.out.println("threads " + n); System.out.flush(); Runtime.getRuntime().halt(0);',
    ),
    expect: (r) => Number(r.stdout.match(/threads (\d+)/)?.[1] ?? 9999) < 100,
  },
]

async function call(path, options = {}) {
  const response = await fetch(BASE + path, { headers: HEADERS, signal: AbortSignal.timeout(10_000), ...options })
  if (!response.ok) throw new Error(`${path} answered ${response.status}: ${await response.text()}`)
  return response.json()
}

// Judge0 refuses to return text with letters like é unless it travels as Base64
const encode = (text) => Buffer.from(text, 'utf8').toString('base64')
const decode = (text) => Buffer.from(text ?? '', 'base64').toString('utf8')

async function run({ code, stdin = '' }) {
  const body = JSON.stringify({ source_code: encode(code), stdin: encode(stdin), language_id: LANGUAGE, cpu_time_limit: 3, wall_time_limit: 8 })
  const { token } = await call('/submissions?base64_encoded=true', { method: 'POST', body })
  const deadline = Date.now() + 45_000
  while (Date.now() < deadline) {
    const result = await call(`/submissions/${token}?base64_encoded=true`)
    if (result.status.id > 2) {
      for (const key of ['stdout', 'stderr', 'compile_output', 'message']) result[key] = decode(result[key])
      return result
    }
    await new Promise((resolve) => setTimeout(resolve, 200))
  }
  throw new Error('no verdict after 45 seconds')
}

// Judge0 needs up to a minute after its start before it answers
async function waitForJudge0() {
  const deadline = Date.now() + 90_000
  let problem
  while (Date.now() < deadline) {
    try {
      const language = await call(`/languages/${LANGUAGE}`)
      return console.log(`Judge0 is ready: ${language.name}`)
    } catch (error) {
      problem = error.message
      if (problem.includes('answered 401')) break
      await new Promise((resolve) => setTimeout(resolve, 1000))
    }
  }
  console.log(`Judge0 is not usable at ${BASE}: ${problem}`)
  process.exit(1)
}

await waitForJudge0()

const denied = await fetch(`${BASE}/languages`, { headers: { 'X-Auth-Token': 'wrong' } })
let failed = denied.status === 401 ? 0 : 1
console.log(`${failed ? 'FAIL' : 'ok  '} requests without our token are refused (${denied.status})`)

async function check(program) {
  const started = Date.now()
  try {
    const result = await run(program)
    const ok = program.expect(result)
    if (!ok) failed++
    console.log(
      `${ok ? 'ok  ' : 'FAIL'} ${program.name}: ${result.status.description}, cpu ${result.time ?? '-'} s, ` +
        `memory ${result.memory ? Math.round(result.memory / 1024) : '-'} MB, answered after ${Date.now() - started} ms`,
    )
    if (!ok) console.log(JSON.stringify(result, null, 2).slice(0, 1500))
  } catch (error) {
    failed++
    console.log(`FAIL ${program.name}: ${error.message}`)
  }
}

// Two at a time, because compose.yaml starts two workers
const waiting = [...PROGRAMS]
const worker = async () => {
  while (waiting.length) await check(waiting.shift())
}
await Promise.all([worker(), worker()])

console.log(failed ? `${failed} failed` : 'all passed')
process.exitCode = failed ? 1 : 0
