package com.liquordb.mcp.dto;

public record LiquorSearchItem(
        Long id,
        String name,
        String nameKo,
        String category,
        String subcategoryName,
        String country,
        String manufacturer,
        Double abv,
        Double averageRating,
        long reviewCount,
        long likeCount,
        boolean discontinued
) {
}
