package com.coderoyale.submission.api;

import com.coderoyale.submission.domain.ValidCode;

record CodeRequest(@ValidCode String sourceCode) {
}
