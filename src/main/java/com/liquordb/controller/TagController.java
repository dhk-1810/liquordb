package com.liquordb.controller;

import com.liquordb.dto.tag.TagSuggestionDto;
import com.liquordb.service.TagService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    // 검색창 태그 자동완성 (검색어 없으면 인기 태그)
    @GetMapping
    public ResponseEntity<List<TagSuggestionDto>> getSuggestions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(tagService.getSuggestions(keyword, limit));
    }
}
