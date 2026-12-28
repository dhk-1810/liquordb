package com.liquordb.repository.liquor;

import com.liquordb.dto.liquor.LiquorScoreDto;
import com.liquordb.dto.liquor.LiquorSummaryDto;
import com.liquordb.entity.*;
import com.liquordb.enums.LiquorCategory;
import com.liquordb.enums.SortLiquorBy;
import com.liquordb.repository.liquor.condition.LiquorSearchCondition;
import com.querydsl.core.types.*;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static com.querydsl.jpa.JPAExpressions.select;

@RequiredArgsConstructor
@Repository
@Slf4j
public class LiquorRepositoryImpl implements CustomLiquorRepository{

    private final JPAQueryFactory queryFactory;
    private final QLiquor liquor = QLiquor.liquor;
    private final QReview review = QReview.review;
    private final QComment comment = QComment.comment;
    private final QLiquorLike liquorLike = QLiquorLike.liquorLike;

    @Override
    public Slice<Liquor> findAll(LiquorSearchCondition condition) {

        int limit = condition.limit();
        List<Liquor> content = queryFactory.selectFrom(liquor)
                .where(
                        categoryEq(condition.category()),
                        subcategoryIdEq(condition.subcategoryId()),
                        keywordContains(condition.keyword()),
                        isDeletedEq(condition.searchDeleted()),
                        tagsAllMatch(condition.tagIds()),
                        cursorCondition(condition.cursor(), condition.idAfter(), condition.sortBy(), condition.descending())
                )
                .orderBy(
                        getOrderSpecifier(condition.descending(), condition.sortBy()),
                        getTieBreakerOrder(condition.descending())
                )
                .limit(limit + 1)
                .fetch();

        boolean hasNext = false;
        if (content.size() > limit) {
            content.remove(limit);
            hasNext = true;
        }

        return new SliceImpl<>(content, PageRequest.ofSize(limit), hasNext);
    }

    @Override
    public Slice<Liquor> findLikedLiquors(UUID userId, LiquorSearchCondition condition) {
        int limit = condition.limit();
        List<Liquor> content = queryFactory.selectFrom(liquor)
                .join(liquorLike).on(liquorLike.liquor.id.eq(liquor.id))
                .where(
                        liquorLike.user.id.eq(userId),
                        isDeletedEq(condition.searchDeleted()),
                        cursorCondition(condition.cursor(), condition.idAfter(), condition.sortBy(), condition.descending())
                )
                .orderBy(
                        getOrderSpecifier(condition.descending(), condition.sortBy()),
                        getTieBreakerOrder(condition.descending())
                )
                .limit(limit + 1)
                .fetch();

        boolean hasNext = false;
        if (content.size() > limit) {
            content.remove(limit);
            hasNext = true;
        }

        return new SliceImpl<>(content, PageRequest.ofSize(limit), hasNext);
    }

    @Override
    public List<LiquorScoreDto> findScoresByIds(Set<Long> activeIds) {
        return queryFactory
                .select(Projections.constructor(LiquorScoreDto.class,
                        liquor.id,
                        ExpressionUtils.as(
                                JPAExpressions.select(review.count()).from(review).where(review.liquor.id.eq(liquor.id)), "reviewCount"),
                        ExpressionUtils.as(
                                JPAExpressions.select(liquorLike.count()).from(liquorLike).where(liquorLike.liquor.id.eq(liquor.id)), "likeCount"),
                        ExpressionUtils.as(
                                JPAExpressions.select(comment.count()).from(comment).where(comment.review.liquor.id.eq(liquor.id)), "commentCount")
                ))
                .from(liquor)
                .where(liquor.id.in(activeIds))
                .fetch();
    }

    @Override
    public List<LiquorScoreDto> findScoresForTotalRanking(Pageable pageable) {
        com.querydsl.core.types.Expression<Long> reviewCountSub = JPAExpressions.select(review.count()).from(review).where(review.liquor.id.eq(liquor.id));
        com.querydsl.core.types.Expression<Long> likeCountSub = JPAExpressions.select(liquorLike.count()).from(liquorLike).where(liquorLike.liquor.id.eq(liquor.id));
        com.querydsl.core.types.Expression<Long> commentCountSub = JPAExpressions.select(comment.count()).from(comment).where(comment.review.liquor.id.eq(liquor.id));

        com.querydsl.core.types.dsl.NumberExpression<Long> scoreExpr = Expressions.numberTemplate(Long.class,
                "({0} * 10) + ({1} * 5) + ({2} * 2)",
                reviewCountSub, likeCountSub, commentCountSub);

        return queryFactory
                .select(Projections.constructor(LiquorScoreDto.class,
                        liquor.id,
                        ExpressionUtils.as(reviewCountSub, "reviewCount"),
                        ExpressionUtils.as(likeCountSub, "likeCount"),
                        ExpressionUtils.as(commentCountSub, "commentCount")
                ))
                .from(liquor)
                .where(liquor.isDeleted.eq(false))
                .orderBy(
                        scoreExpr.desc(),
                        liquor.id.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();
    }

    /**
     * Predicates
     */

    private Predicate cursorCondition(String cursor, Long idAfter, SortLiquorBy sortBy, boolean descending) {
        if (!StringUtils.hasText(cursor)) {
            return null; // 첫 페이지 조회
        }
        // 주 커서
        try {
            return switch (sortBy) {
                case LIQUOR_ID -> {
                    Long idCursor = Long.parseLong(cursor);
                    yield descending ? liquor.id.lt(idCursor) : liquor.id.gt(idCursor);
                }
                case LIKE_COUNT -> {
                    Long likeCountCursor = Long.parseLong(cursor);
                    com.querydsl.core.types.dsl.BooleanExpression mainCond = descending
                            ? liquor.likeCount.lt(likeCountCursor)
                            : liquor.likeCount.gt(likeCountCursor);
                    if (idAfter != null) {
                        com.querydsl.core.types.dsl.BooleanExpression tieBreaker = descending
                                ? liquor.likeCount.eq(likeCountCursor).and(liquor.id.lt(idAfter))
                                : liquor.likeCount.eq(likeCountCursor).and(liquor.id.gt(idAfter));
                        yield mainCond.or(tieBreaker);
                    }
                    yield mainCond;
                }
                case AVERAGE_RATING -> {
                    Double avgRatingCursor = Double.parseDouble(cursor);
                    com.querydsl.core.types.dsl.BooleanExpression mainCond = descending
                            ? liquor.averageRating.lt(avgRatingCursor)
                            : liquor.averageRating.gt(avgRatingCursor);
                    if (idAfter != null) {
                        com.querydsl.core.types.dsl.BooleanExpression tieBreaker = descending
                                ? liquor.averageRating.eq(avgRatingCursor).and(liquor.id.lt(idAfter))
                                : liquor.averageRating.eq(avgRatingCursor).and(liquor.id.gt(idAfter));
                        yield mainCond.or(tieBreaker);
                    }
                    yield mainCond;
                }
                default -> null;
            };
        } catch (NumberFormatException e) {
            log.warn("잘못된 형식의 커서 값이 입력되었습니다: {}", cursor);
            return null;
        }

    }

    private Predicate categoryEq(LiquorCategory category) {
        return category != null ? liquor.category.eq(category) : null;
    }

    private Predicate subcategoryIdEq(Long subcategoryId) {
        return subcategoryId != null ? liquor.subcategoryId.eq(subcategoryId) : null;
    }

    /**
     * 이름(영문/한글), 제조사, 소분류명(영문/한글), 태그명 중 하나라도 부분 일치하면 조회한다.
     * 공백을 제거하고 비교해 "싱글몰트"와 "싱글 몰트"를 같은 검색어로 취급한다.
     * 데이터가 많아져 성능 문제가 생기면 이 메서드만 MySQL FULLTEXT(ngram) 검색으로 교체한다.
     */
    private Predicate keywordContains(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String pattern = "%" + keyword.replaceAll("\\s+", "").toLowerCase(Locale.ROOT) + "%";

        QLiquorSubcategory subcategory = QLiquorSubcategory.liquorSubcategory;
        QLiquorTag keywordLiquorTag = new QLiquorTag("keywordLiquorTag");

        return normalized(liquor.name).like(pattern)
                .or(normalized(liquor.nameKo).like(pattern))
                .or(normalized(liquor.manufacturer).like(pattern))
                .or(liquor.subcategoryId.in(
                        select(subcategory.id)
                                .from(subcategory)
                                .where(normalized(subcategory.name).like(pattern)
                                        .or(normalized(subcategory.nameKo).like(pattern)))
                ))
                .or(select(keywordLiquorTag.liquor.id)
                        .from(keywordLiquorTag)
                        .where(keywordLiquorTag.liquor.id.eq(liquor.id),
                                normalized(keywordLiquorTag.tag.name).like(pattern))
                        .exists());
    }

    private StringExpression normalized(StringExpression path) {
        return Expressions.stringTemplate("replace(lower({0}), ' ', '')", path);
    }

    private Predicate isDeletedEq(Boolean searchDeleted) {
        return searchDeleted != null ? liquor.isDeleted.eq(searchDeleted) : null;
    }

    private Predicate tagsAllMatch(List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return null;
        }
        QLiquorTag subLiquorTag = new QLiquorTag("subLiquorTag"); // 서브쿼리의 LiquorTag는 메인쿼리와 분리 필요.

        return liquor.id.in(
                select(subLiquorTag.liquor.id)
                        .from(subLiquorTag)
                        .where(subLiquorTag.tag.id.in(tagIds))
                        .groupBy(subLiquorTag.liquor.id)
                        // 그룹화된 liquor_id 중 태그 개수 == 선택한 개수인 것만 필터링
                        .having(subLiquorTag.liquor.id.count().eq((long) tagIds.size()))
        );
    }

    /**
     * OrderSpecifiers
     */

    private OrderSpecifier<?> getOrderSpecifier(boolean descending, SortLiquorBy sortBy) {
        Order order = descending ? Order.DESC : Order.ASC;
        switch (sortBy) {
            case LIQUOR_ID -> {
                return new OrderSpecifier<>(order, liquor.id);
            }
            case LIKE_COUNT -> {
                return new OrderSpecifier<>(order, liquor.likeCount);
            }
            case AVERAGE_RATING -> {
                return new OrderSpecifier<>(order, liquor.averageRating);
            }
            default -> {
                return null;
            }
        }
    }

    private OrderSpecifier<?> getTieBreakerOrder(boolean descending) {
        Order order = descending ? Order.DESC : Order.ASC;
        return new OrderSpecifier<>(order, liquor.id);
    }
}
