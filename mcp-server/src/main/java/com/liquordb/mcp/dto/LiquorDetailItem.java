package com.liquordb.mcp.dto;

import java.util.List;
import java.util.Map;

public record LiquorDetailItem(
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
        boolean discontinued,
        List<String> tags,
        Map<String, Object> detailAttributes
) {
}
