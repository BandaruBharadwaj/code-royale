import { useState } from 'react'

import { describeError } from '../api/errors.js'
import { buyAvatar, getAvatars } from '../api/progress.js'
import { useProgress } from '../progress/progress.js'
import Avatar from './Avatar.jsx'
import { AVATARS } from './avatars.js'
import { count } from './progressLabels.js'
import { useLoaded } from './useLoaded.js'
import './AvatarPicker.css'

/** Part of a form: the field avatarKey. Avatars that are not free can be bought here. */
export default function AvatarPicker({ current }) {
  const { refresh } = useProgress()
  const { data, error } = useLoaded(getAvatars)
  const [bought, setBought] = useState(null)
  const [chosen, setChosen] = useState(current)
  const [isBuying, setIsBuying] = useState(false)
  const [problem, setProblem] = useState(null)
  const shop = bought ?? data

  async function buy({ key, price }) {
    const { label } = AVATARS[key]
    const question = `Buy ${label} for ${count(price, 'coin')}? You will have ${count(shop.coins - price, 'coin')} left.`
    if (isBuying || !window.confirm(question)) return
    setIsBuying(true)
    setProblem(null)
    try {
      setBought(await buyAvatar(key))
      setChosen(key)
      refresh()
    } catch (reason) {
      setProblem(describeError(reason).message)
    } finally {
      setIsBuying(false)
    }
  }

  // Without this field, the avatar stays as it is
  if (error) return <p className="avatar-picker__note">The avatars could not be loaded. {error}</p>
  if (!shop) return <p className="avatar-picker__note">Loading avatars…</p>

  const known = shop.avatars.filter(({ key }) => Object.hasOwn(AVATARS, key))
  const offers = known.filter(({ owned }) => !owned)
  return (
    <>
      <fieldset className="avatar-picker">
        <legend>Avatar</legend>
        <div className="avatar-picker__options">
          {known
            .filter(({ owned }) => owned)
            .map(({ key }) => (
              <label key={key}>
                <input
                  type="radio"
                  name="avatarKey"
                  value={key}
                  checked={key === chosen}
                  // The button that bought it is gone, so the keyboard continues here
                  autoFocus={bought !== null && key === chosen}
                  onChange={() => setChosen(key)}
                />
                <Avatar avatarKey={key} />
                {AVATARS[key].label}
              </label>
            ))}
        </div>
      </fieldset>
      {offers.length > 0 && (
        <section aria-label="More avatars">
          <p className="avatar-picker__note" role="status">
            More avatars. You have {count(shop.coins, 'coin')}, and every 10 XP bring another one.
          </p>
          {problem && (
            <p className="form-error" role="alert">
              {problem}
            </p>
          )}
          <ul className="avatar-picker__options">
            {offers.map((offer) => (
              <li key={offer.key}>
                <Avatar avatarKey={offer.key} />
                {AVATARS[offer.key].label}
                <button
                  className="button button--quiet"
                  type="button"
                  aria-label={`Buy ${AVATARS[offer.key].label} for ${count(offer.price, 'coin')}`}
                  disabled={offer.price > shop.coins}
                  onClick={() => buy(offer)}
                >
                  {count(offer.price, 'coin')}
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  )
}
