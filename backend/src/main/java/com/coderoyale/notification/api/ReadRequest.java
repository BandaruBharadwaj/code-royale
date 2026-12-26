package com.coderoyale.notification.api;

import jakarta.validation.constraints.NotNull;

/** @param upTo the id of the newest notification that the player has seen */
record ReadRequest(@NotNull(message = "Send the id of the newest notification") Long upTo) {
}
