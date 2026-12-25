package com.coderoyale.matchmaking.api;

import com.coderoyale.question.domain.Difficulty;

import jakarta.validation.constraints.NotNull;

record DifficultyRequest(@NotNull(message = "Choose a difficulty") Difficulty difficulty) {

}
