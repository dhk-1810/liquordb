package com.liquordb.mcp.repository;

import com.liquordb.mcp.dto.LiquorDetailItem;
import com.liquordb.mcp.dto.LiquorSearchItem;
import com.liquordb.mcp.dto.NoticeItem;
import com.liquordb.mcp.dto.PopularLiquorItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class LiquorReadRepositoryTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private LiquorReadRepository liquorReadRepository;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS liquor_ranking");
        jdbcTemplate.execute("DROP TABLE IF EXISTS liquors_tags");
        jdbcTemplate.execute("DROP TABLE IF EXISTS tags");
        jdbcTemplate.execute("DROP TABLE IF EXISTS liquor_details");
        jdbcTemplate.execute("DROP TABLE IF EXISTS liquor_subcategories");
        jdbcTemplate.execute("DROP TABLE IF EXISTS liquors");
        jdbcTemplate.execute("DROP TABLE IF EXISTS notices");

        jdbcTemplate.execute("""
                CREATE TABLE liquor_subcategories (
                    id BIGINT PRIMARY KEY,
                    name VARCHAR(50) NOT NULL,
                    name_ko VARCHAR(50),
                    category VARCHAR(50) NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE liquors (
                    id BIGINT PRIMARY KEY,
                    is_deleted BOOLEAN NOT NULL,
                    name VARCHAR(100) NOT NULL,
                    name_ko VARCHAR(100),
                    category VARCHAR(20) NOT NULL,
                    subcategory_id BIGINT NOT NULL,
                    country VARCHAR(50) NOT NULL,
                    manufacturer VARCHAR(50) NOT NULL,
                    abv DOUBLE NOT NULL,
                    average_rating DOUBLE NOT NULL,
                    review_count BIGINT NOT NULL,
                    like_count BIGINT NOT NULL,
                    is_discontinued BOOLEAN NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE liquor_details (
                    liquor_id BIGINT PRIMARY KEY,
                    liquor_type VARCHAR(31),
                    cask_type VARCHAR(100),
                    age INT,
                    grape_variety VARCHAR(100),
                    vintage INT,
                    region VARCHAR(100),
                    malts VARCHAR(100),
                    hops VARCHAR(100),
                    ibu DOUBLE,
                    glass VARCHAR(100),
                    instructions TEXT,
                    ingredients TEXT
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE tags (
                    id BIGINT PRIMARY KEY,
                    name VARCHAR(20) NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE liquors_tags (
                    liquor_id BIGINT NOT NULL,
                    tag_id BIGINT NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE liquor_ranking (
                    id BIGINT PRIMARY KEY,
                    period_type INT NOT NULL,
                    liquor_id BIGINT NOT NULL,
                    score BIGINT NOT NULL,
                    ranking INT NOT NULL,
                    created_at TIMESTAMP
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE notices (
                    id BIGINT PRIMARY KEY,
                    title VARCHAR(100) NOT NULL,
                    content TEXT NOT NULL,
                    is_pinned BOOLEAN NOT NULL,
                    is_deleted BOOLEAN NOT NULL,
                    created_at TIMESTAMP
                )
                """);

        jdbcTemplate.update("INSERT INTO liquor_subcategories VALUES (1, 'Single Malt', '싱글 몰트', 'WHISKY')");
        jdbcTemplate.update("""
                INSERT INTO liquors VALUES
                (10, false, 'Talisker 10', '탈리스커 10년', 'WHISKY', 1, 'GB', 'Talisker', 45.8, 4.6, 25, 100, false),
                (11, true, 'Deleted Whisky', '삭제된 위스키', 'WHISKY', 1, 'GB', 'Unknown', 40.0, 5.0, 10, 50, false)
                """);
        jdbcTemplate.update("""
                INSERT INTO liquor_details (liquor_id, liquor_type, cask_type, age)
                VALUES (10, 'WHISKY', 'Refill American Oak', 10)
                """);
        jdbcTemplate.update("INSERT INTO tags VALUES (1, '피트'), (2, '하이볼')");
        jdbcTemplate.update("INSERT INTO liquors_tags VALUES (10, 1), (10, 2)");
        jdbcTemplate.update("INSERT INTO liquor_ranking VALUES (1, 2, 10, 999, 1, CURRENT_TIMESTAMP)");
        jdbcTemplate.update("""
                INSERT INTO notices VALUES
                (1, '서비스 점검 안내', '새벽 2시 점검 예정', true, false, CURRENT_TIMESTAMP),
                (2, '삭제된 공지', '보이면 안됨', false, true, CURRENT_TIMESTAMP)
                """);
    }

    @Test
    void readOnlyToolsExcludeDeletedDataAndReturnExpectedFields() {
        List<LiquorSearchItem> searched = liquorReadRepository.searchLiquors(
                "탈리스커", "WHISKY", "GB", 40.0, 50.0, 4.0, true, "RATING", 5
        );
        assertThat(searched).hasSize(1);
        assertThat(searched.get(0).nameKo()).isEqualTo("탈리스커 10년");

        Optional<LiquorDetailItem> detail = liquorReadRepository.findLiquorDetail(10L);
        assertThat(detail).isPresent();
        assertThat(detail.get().tags()).containsExactly("피트", "하이볼");
        assertThat(detail.get().detailAttributes()).containsEntry("age", 10);

        List<PopularLiquorItem> popular = liquorReadRepository.findPopularLiquors("WEEKLY", "WHISKY", 5);
        assertThat(popular).hasSize(1);
        assertThat(popular.get(0).liquorId()).isEqualTo(10L);

        List<NoticeItem> notices = liquorReadRepository.findRecentNotices(5);
        assertThat(notices).hasSize(1);
        assertThat(notices.get(0).title()).isEqualTo("서비스 점검 안내");
    }

    @Test
    void searchLiquorsMatchesSubcategoryAndTagNamesIgnoringSpaces() {
        List<LiquorSearchItem> bySubcategory = liquorReadRepository.searchLiquors(
                "싱글몰트", null, null, null, null, null, null, null, 5
        );
        assertThat(bySubcategory).extracting(LiquorSearchItem::id).containsExactly(10L);

        List<LiquorSearchItem> bySubcategoryEn = liquorReadRepository.searchLiquors(
                "single malt", null, null, null, null, null, null, null, 5
        );
        assertThat(bySubcategoryEn).extracting(LiquorSearchItem::id).containsExactly(10L);

        List<LiquorSearchItem> byTag = liquorReadRepository.searchLiquors(
                "피트", null, null, null, null, null, null, null, 5
        );
        assertThat(byTag).extracting(LiquorSearchItem::id).containsExactly(10L);

        List<LiquorSearchItem> noMatch = liquorReadRepository.searchLiquors(
                "스위트", null, null, null, null, null, null, null, 5
        );
        assertThat(noMatch).isEmpty();
    }
}
