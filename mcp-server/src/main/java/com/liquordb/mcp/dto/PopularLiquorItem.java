package com.liquordb.mcp.dto;

public record PopularLiquorItem(
        int ranking,
        long score,
        Long liquorId,
        String name,
        String nameKo,
        String category,
        String country,
        Double abv,
        Double averageRating,
        long reviewCount
) {
}
