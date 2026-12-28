package com.liquordb.service;

import com.liquordb.dto.PageResponse;
import com.liquordb.dto.tag.TagListGetRequest;
import com.liquordb.dto.tag.TagResponseDto;
import com.liquordb.dto.tag.TagSuggestionDto;
import com.liquordb.entity.Tag;
import com.liquordb.enums.SortDirection;
import com.liquordb.exception.tag.TagNotFoundException;
import com.liquordb.mapper.TagMapper;
import com.liquordb.repository.tag.TagRepository;
import com.liquordb.repository.tag.TagSearchCondition;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service
public class TagService {

    private static final int DEFAULT_SUGGESTION_LIMIT = 10;
    private static final int MAX_SUGGESTION_LIMIT = 20;

    private final TagRepository tagRepository;

    // 검색창 태그 자동완성
    @Transactional(readOnly = true)
    public List<TagSuggestionDto> getSuggestions(String keyword, Integer limit) {
        int safeLimit = (limit == null || limit <= 0)
                ? DEFAULT_SUGGESTION_LIMIT
                : Math.min(limit, MAX_SUGGESTION_LIMIT);
        return tagRepository.findSuggestions(keyword, safeLimit);
    }

    /**
     * 관리자용 메서드들
     */

    // 태그 전체 목록 조회
    @Transactional(readOnly = true)
    public PageResponse<TagResponseDto> getAll(TagListGetRequest request) {

        int page = request.page() == null
                ? 0
                : request.page();
        int limit = request.limit() == null
                ? 50
                : request.limit();
        boolean descending = request.sortDirection() == SortDirection.DESC;
        TagSearchCondition condition = new TagSearchCondition(request.keyword(), page, limit, descending);

        Page<TagResponseDto> tags = tagRepository.findAll(condition)
                .map(TagMapper::toDto);

        return PageResponse.from(tags);
    }
}
