package com.coderoyale.common;

/**
 * Where a player stands in a ranking.
 *
 * @param value the points of this ranking
 * @param place players with equal points share a place
 */
public record Placement(Long userId, Long value, Long place) {
}
