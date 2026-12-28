package com.liquordb.repository.tag;

import com.liquordb.dto.tag.TagSuggestionDto;
import com.liquordb.entity.QLiquor;
import com.liquordb.entity.QLiquorTag;
import com.liquordb.entity.QTag;
import com.liquordb.entity.Tag;
import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@RequiredArgsConstructor
@Repository
public class TagRepositoryImpl implements CustomTagRepository {

    private final JPAQueryFactory queryFactory;
    private final QTag tag = QTag.tag;

    @Override
    public Page<Tag> findAll(TagSearchCondition condition) {
        int limit = condition.limit();
        int page = condition.page();
        List<Tag> content = queryFactory.selectFrom(tag)
                .where(
                        keywordContains(condition.keyword())
                )
                .orderBy(
                        getOrderSpecifier(condition.descending())
                )
                .offset((long) page * limit)
                .limit(limit)
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(tag.count())
                .from(tag)
                .where(
                        keywordContains(condition.keyword())
                );
        return PageableExecutionUtils.getPage(content, PageRequest.of(page, limit), countQuery::fetchOne);
    }

    /**
     * 검색창 자동완성용 태그 조회.
     * 삭제되지 않은 주류가 1개 이상 달린 태그만 반환하며, 검색어로 시작하는 태그를 먼저, 그다음 주류 수 많은 순으로 정렬한다.
     * 검색어가 없으면 주류 수 기준 인기 태그를 반환한다.
     */
    @Override
    public List<TagSuggestionDto> findSuggestions(String keyword, int limit) {
        QLiquorTag liquorTag = QLiquorTag.liquorTag;
        QLiquor liquor = QLiquor.liquor;
        NumberExpression<Long> liquorCount = liquor.id.count();

        JPAQuery<TagSuggestionDto> query = queryFactory
                .select(Projections.constructor(TagSuggestionDto.class, tag.id, tag.name, liquorCount))
                .from(tag)
                .join(liquorTag).on(liquorTag.tag.id.eq(tag.id))
                .join(liquor).on(liquor.id.eq(liquorTag.liquor.id), liquor.isDeleted.isFalse())
                .groupBy(tag.id, tag.name);

        if (StringUtils.hasText(keyword)) {
            String normalizedKeyword = keyword.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
            StringExpression normalizedName = Expressions.stringTemplate("replace(lower({0}), ' ', '')", tag.name);
            query.where(normalizedName.like("%" + normalizedKeyword + "%"))
                    // 검색어로 시작하는 태그 우선 (0/1을 바인딩 파라미터가 아닌 리터럴로 두기 위해 템플릿 사용)
                    .orderBy(Expressions.numberTemplate(Integer.class,
                            "case when {0} like {1} then 0 else 1 end",
                            normalizedName, normalizedKeyword + "%").asc());
        }

        return query
                .orderBy(liquorCount.desc(), tag.name.asc())
                .limit(limit)
                .fetch();
    }

    /**
     * predicates
     */

    private BooleanExpression keywordContains(String keyword) {
        return keyword != null ? tag.name.contains(keyword) : null;
    }

    /**
     * OrderSpecifiers
     */

    private OrderSpecifier<?> getOrderSpecifier(boolean descending) {
        Order order = descending ? Order.DESC : Order.ASC;
        return new OrderSpecifier<>(order, tag.id);
    }
}
