package com.liquordb.repository.tag;

import com.liquordb.dto.tag.TagSuggestionDto;
import com.liquordb.entity.Tag;
import org.springframework.data.domain.Page;

import java.util.List;

public interface CustomTagRepository {
    Page<Tag> findAll(TagSearchCondition condition);

    List<TagSuggestionDto> findSuggestions(String keyword, int limit);
}
