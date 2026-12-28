package com.liquordb.mcp.repository;

import com.liquordb.mcp.dto.LiquorDetailItem;
import com.liquordb.mcp.dto.LiquorSearchItem;
import com.liquordb.mcp.dto.NoticeItem;
import com.liquordb.mcp.dto.PopularLiquorItem;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class LiquorReadRepository {

    private static final int MAX_LIMIT = 20;

    private final JdbcClient jdbcClient;

    public List<LiquorSearchItem> searchLiquors(
            String keyword,
            String category,
            String country,
            Double minAbv,
            Double maxAbv,
            Double minRating,
            Boolean excludeDiscontinued,
            String sortBy,
            Integer limit
    ) {
        int safeLimit = sanitizeLimit(limit, 10);
        StringBuilder sql = new StringBuilder("""
                SELECT l.id, l.name, l.name_ko, l.category,
                       COALESCE(sc.name_ko, sc.name) AS subcategory_name,
                       l.country, l.manufacturer, l.abv,
                       l.average_rating, l.review_count, l.like_count, l.is_discontinued
                FROM liquors l
                LEFT JOIN liquor_subcategories sc ON l.subcategory_id = sc.id
                WHERE l.is_deleted = false
                """);

        Map<String, Object> params = new LinkedHashMap<>();

        if (keyword != null && !keyword.isBlank()) {
            // 공백을 제거하고 비교해 "싱글몰트"와 "싱글 몰트"를 같은 검색어로 취급한다.
            sql.append("""
                     AND (REPLACE(LOWER(l.name), ' ', '') LIKE :kw
                          OR REPLACE(LOWER(l.name_ko), ' ', '') LIKE :kw
                          OR REPLACE(LOWER(l.manufacturer), ' ', '') LIKE :kw
                          OR REPLACE(LOWER(sc.name), ' ', '') LIKE :kw
                          OR REPLACE(LOWER(sc.name_ko), ' ', '') LIKE :kw
                          OR EXISTS (
                              SELECT 1
                              FROM liquors_tags lt
                              JOIN tags t ON lt.tag_id = t.id
                              WHERE lt.liquor_id = l.id
                                AND REPLACE(LOWER(t.name), ' ', '') LIKE :kw
                          ))
                    """);
            params.put("kw", "%" + keyword.replaceAll("\\s+", "").toLowerCase(Locale.ROOT) + "%");
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND l.category = :category");
            params.put("category", category.trim().toUpperCase(Locale.ROOT));
        }
        if (country != null && !country.isBlank()) {
            sql.append(" AND l.country = :country");
            params.put("country", country.trim().toUpperCase(Locale.ROOT));
        }
        if (minAbv != null) {
            sql.append(" AND l.abv >= :minAbv");
            params.put("minAbv", minAbv);
        }
        if (maxAbv != null) {
            sql.append(" AND l.abv <= :maxAbv");
            params.put("maxAbv", maxAbv);
        }
        if (minRating != null) {
            sql.append(" AND l.average_rating >= :minRating");
            params.put("minRating", minRating);
        }
        if (Boolean.TRUE.equals(excludeDiscontinued)) {
            sql.append(" AND l.is_discontinued = false");
        }

        sql.append(" ORDER BY ").append(resolveSortOrder(sortBy));
        sql.append(" LIMIT :limit");
        params.put("limit", safeLimit);

        JdbcClient.StatementSpec statement = jdbcClient.sql(sql.toString());
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            statement = statement.param(entry.getKey(), entry.getValue());
        }

        return statement.query((rs, rowNum) -> new LiquorSearchItem(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("name_ko"),
                rs.getString("category"),
                rs.getString("subcategory_name"),
                rs.getString("country"),
                rs.getString("manufacturer"),
                rs.getDouble("abv"),
                rs.getDouble("average_rating"),
                rs.getLong("review_count"),
                rs.getLong("like_count"),
                rs.getBoolean("is_discontinued")
        )).list();
    }

    public Optional<LiquorDetailItem> findLiquorDetail(Long liquorId) {
        String sql = """
                SELECT l.id, l.name, l.name_ko, l.category,
                       COALESCE(sc.name_ko, sc.name) AS subcategory_name,
                       l.country, l.manufacturer, l.abv,
                       l.average_rating, l.review_count, l.like_count, l.is_discontinued,
                       d.liquor_type, d.cask_type, d.age,
                       d.grape_variety, d.vintage, d.region,
                       d.malts, d.hops, d.ibu,
                       d.glass, d.instructions, d.ingredients
                FROM liquors l
                LEFT JOIN liquor_subcategories sc ON l.subcategory_id = sc.id
                LEFT JOIN liquor_details d ON l.id = d.liquor_id
                WHERE l.id = :liquorId AND l.is_deleted = false
                """;

        List<String> tags = jdbcClient.sql("""
                        SELECT t.name
                        FROM liquors_tags lt
                        JOIN tags t ON lt.tag_id = t.id
                        WHERE lt.liquor_id = :liquorId
                        ORDER BY t.name ASC
                        """)
                .param("liquorId", liquorId)
                .query(String.class)
                .list();

        return jdbcClient.sql(sql)
                .param("liquorId", liquorId)
                .query((rs, rowNum) -> {
                    Map<String, Object> attrs = new LinkedHashMap<>();
                    putIfNotNull(attrs, "liquorType", rs.getString("liquor_type"));
                    putIfNotNull(attrs, "caskType", rs.getString("cask_type"));
                    putIfNotNull(attrs, "age", rs.getObject("age"));
                    putIfNotNull(attrs, "grapeVariety", rs.getString("grape_variety"));
                    putIfNotNull(attrs, "vintage", rs.getObject("vintage"));
                    putIfNotNull(attrs, "region", rs.getString("region"));
                    putIfNotNull(attrs, "malts", rs.getString("malts"));
                    putIfNotNull(attrs, "hops", rs.getString("hops"));
                    putIfNotNull(attrs, "ibu", rs.getObject("ibu"));
                    putIfNotNull(attrs, "glass", rs.getString("glass"));
                    putIfNotNull(attrs, "instructions", rs.getString("instructions"));
                    putIfNotNull(attrs, "ingredients", rs.getString("ingredients"));

                    return new LiquorDetailItem(
                            rs.getLong("id"),
                            rs.getString("name"),
                            rs.getString("name_ko"),
                            rs.getString("category"),
                            rs.getString("subcategory_name"),
                            rs.getString("country"),
                            rs.getString("manufacturer"),
                            rs.getDouble("abv"),
                            rs.getDouble("average_rating"),
                            rs.getLong("review_count"),
                            rs.getLong("like_count"),
                            rs.getBoolean("is_discontinued"),
                            tags,
                            attrs
                    );
                })
                .optional();
    }

    public List<PopularLiquorItem> findPopularLiquors(String periodType, String category, Integer limit) {
        int safeLimit = sanitizeLimit(limit, 10);
        int periodOrdinal = resolvePeriodOrdinal(periodType);

        StringBuilder sql = new StringBuilder("""
                SELECT r.ranking, r.score, l.id AS liquor_id,
                       l.name, l.name_ko, l.category, l.country,
                       l.abv, l.average_rating, l.review_count
                FROM liquor_ranking r
                JOIN liquors l ON r.liquor_id = l.id
                WHERE l.is_deleted = false
                  AND r.period_type = :periodType
                """);

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("periodType", periodOrdinal);

        if (category != null && !category.isBlank()) {
            sql.append(" AND l.category = :category");
            params.put("category", category.trim().toUpperCase(Locale.ROOT));
        }

        sql.append(" ORDER BY r.ranking ASC LIMIT :limit");
        params.put("limit", safeLimit);

        JdbcClient.StatementSpec statement = jdbcClient.sql(sql.toString());
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            statement = statement.param(entry.getKey(), entry.getValue());
        }

        List<PopularLiquorItem> ranked = statement.query((rs, rowNum) -> new PopularLiquorItem(
                rs.getInt("ranking"),
                rs.getLong("score"),
                rs.getLong("liquor_id"),
                rs.getString("name"),
                rs.getString("name_ko"),
                rs.getString("category"),
                rs.getString("country"),
                rs.getDouble("abv"),
                rs.getDouble("average_rating"),
                rs.getLong("review_count")
        )).list();

        if (!ranked.isEmpty()) {
            return ranked;
        }

        return findPopularFallbackByLikes(category, safeLimit);
    }

    public List<NoticeItem> findRecentNotices(Integer limit) {
        int safeLimit = sanitizeLimit(limit, 5);
        String sql = """
                SELECT id, title, content, is_pinned, created_at
                FROM notices
                WHERE is_deleted = false
                ORDER BY is_pinned DESC, created_at DESC, id DESC
                LIMIT :limit
                """;

        return jdbcClient.sql(sql)
                .param("limit", safeLimit)
                .query((rs, rowNum) -> {
                    Timestamp ts = rs.getTimestamp("created_at");
                    LocalDateTime createdAt = ts != null ? ts.toLocalDateTime() : null;
                    return new NoticeItem(
                            rs.getLong("id"),
                            rs.getString("title"),
                            rs.getString("content"),
                            rs.getBoolean("is_pinned"),
                            createdAt
                    );
                })
                .list();
    }

    private List<PopularLiquorItem> findPopularFallbackByLikes(String category, int safeLimit) {
        StringBuilder sql = new StringBuilder("""
                SELECT l.id AS liquor_id, l.name, l.name_ko, l.category, l.country,
                       l.abv, l.average_rating, l.review_count, l.like_count
                FROM liquors l
                WHERE l.is_deleted = false
                """);

        Map<String, Object> params = new LinkedHashMap<>();
        if (category != null && !category.isBlank()) {
            sql.append(" AND l.category = :category");
            params.put("category", category.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY l.like_count DESC, l.average_rating DESC, l.id DESC LIMIT :limit");
        params.put("limit", safeLimit);

        JdbcClient.StatementSpec statement = jdbcClient.sql(sql.toString());
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            statement = statement.param(entry.getKey(), entry.getValue());
        }

        return statement.query((rs, rowNum) -> new PopularLiquorItem(
                rowNum + 1,
                rs.getLong("like_count"),
                rs.getLong("liquor_id"),
                rs.getString("name"),
                rs.getString("name_ko"),
                rs.getString("category"),
                rs.getString("country"),
                rs.getDouble("abv"),
                rs.getDouble("average_rating"),
                rs.getLong("review_count")
        )).list();
    }

    private String resolveSortOrder(String sortBy) {
        if (sortBy == null) {
            return "l.average_rating DESC, l.review_count DESC, l.id DESC";
        }
        return switch (sortBy.trim().toUpperCase(Locale.ROOT)) {
            case "LIKES" -> "l.like_count DESC, l.id DESC";
            case "REVIEWS" -> "l.review_count DESC, l.average_rating DESC, l.id DESC";
            case "ABV_ASC" -> "l.abv ASC, l.average_rating DESC";
            case "ABV_DESC" -> "l.abv DESC, l.average_rating DESC";
            default -> "l.average_rating DESC, l.review_count DESC, l.id DESC";
        };
    }

    private int resolvePeriodOrdinal(String periodType) {
        if (periodType == null || periodType.isBlank()) {
            return 2; // WEEKLY
        }
        return switch (periodType.trim().toUpperCase(Locale.ROOT)) {
            case "THREE_HOURS" -> 0;
            case "DAILY" -> 1;
            case "TOTAL" -> 3;
            default -> 2; // WEEKLY
        };
    }

    private int sanitizeLimit(Integer limit, int defaultValue) {
        if (limit == null || limit <= 0) {
            return defaultValue;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private void putIfNotNull(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
