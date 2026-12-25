package com.coderoyale.status;

import java.time.Instant;

record StatusResponse(String name, String status, Instant serverTime) {
}
