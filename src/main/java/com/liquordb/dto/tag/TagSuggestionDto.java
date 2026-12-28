package com.liquordb.dto.tag;

/**
 * 검색창 태그 자동완성 응답. liquorCount는 해당 태그가 붙은 삭제되지 않은 주류 수.
 */
public record TagSuggestionDto(
        Long id,
        String name,
        Long liquorCount
) {
}
