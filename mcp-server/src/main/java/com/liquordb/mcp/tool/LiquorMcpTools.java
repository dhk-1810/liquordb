package com.liquordb.mcp.tool;

import com.liquordb.mcp.dto.LiquorDetailItem;
import com.liquordb.mcp.dto.LiquorSearchItem;
import com.liquordb.mcp.dto.NoticeItem;
import com.liquordb.mcp.dto.PopularLiquorItem;
import com.liquordb.mcp.repository.LiquorReadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiquorMcpTools {

    private final LiquorReadRepository liquorReadRepository;

    @Tool(
            name = "searchLiquors",
            description = "조건에 맞는 주류 목록을 MySQL에서 검색합니다. 키워드, 주종(BEER/WINE/WHISKY/COCKTAIL/OTHER), 국가, 도수 범위, 최소 평점, 단종 제외, 정렬 기준을 지정할 수 있습니다."
    )
    public List<LiquorSearchItem> searchLiquors(
            @ToolParam(description = "검색어 (영문명, 한글명, 제조사, 소분류명, 태그명 부분 일치, 공백 무시). 맛·향·스타일 질문은 '피트', '싱글몰트'처럼 핵심 단어 하나만 넣으세요.", required = false) String keyword,
            @ToolParam(description = "주종 대분류: BEER, WINE, WHISKY, COCKTAIL, OTHER 중 하나", required = false) String category,
            @ToolParam(description = "제조국 코드: KR(대한민국), US(미국), JP(일본), FR(프랑스), GB(영국/스코틀랜드), DE(독일), RU(러시아), UNKNOWN 중 하나", required = false) String country,
            @ToolParam(description = "최소 도수 (예: 40.0)", required = false) Double minAbv,
            @ToolParam(description = "최대 도수 (예: 50.0)", required = false) Double maxAbv,
            @ToolParam(description = "최소 평균 평점 (0.0~5.0)", required = false) Double minRating,
            @ToolParam(description = "true면 단종되지 않은 주류만 조회", required = false) Boolean excludeDiscontinued,
            @ToolParam(description = "정렬 기준: RATING(기본), LIKES, REVIEWS, ABV_ASC, ABV_DESC", required = false) String sortBy,
            @ToolParam(description = "최대 결과 개수 (기본 10, 최대 20)", required = false) Integer limit
    ) {
        log.info("MCP Tool searchLiquors called: keyword={}, category={}, country={}, abv={}~{}",
                keyword, category, country, minAbv, maxAbv);
        return liquorReadRepository.searchLiquors(
                keyword, category, country, minAbv, maxAbv, minRating, excludeDiscontinued, sortBy, limit
        );
    }

    @Tool(
            name = "getLiquorDetail",
            description = "주류 ID로 상세 스펙(도수, 제조사, 캐스크/품종/홉/재료 등 상세 정보, 태그, 평균 평점, 리뷰 수)을 조회합니다."
    )
    public LiquorDetailItem getLiquorDetail(
            @ToolParam(description = "조회할 주류의 ID") Long liquorId
    ) {
        log.info("MCP Tool getLiquorDetail called: liquorId={}", liquorId);
        return liquorReadRepository.findLiquorDetail(liquorId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않거나 삭제된 주류입니다. liquorId=" + liquorId));
    }

    @Tool(
            name = "getPopularLiquors",
            description = "기간별 인기 주류 랭킹을 조회합니다. 랭킹 집계가 없으면 좋아요 순으로 대체 반환합니다."
    )
    public List<PopularLiquorItem> getPopularLiquors(
            @ToolParam(description = "기간: THREE_HOURS, DAILY, WEEKLY(기본), TOTAL", required = false) String periodType,
            @ToolParam(description = "주종 필터: BEER, WINE, WHISKY, COCKTAIL, OTHER", required = false) String category,
            @ToolParam(description = "최대 결과 개수 (기본 10, 최대 20)", required = false) Integer limit
    ) {
        log.info("MCP Tool getPopularLiquors called: periodType={}, category={}, limit={}", periodType, category, limit);
        return liquorReadRepository.findPopularLiquors(periodType, category, limit);
    }

    @Tool(
            name = "getRecentNotices",
            description = "삭제되지 않은 최신 공지사항 목록을 상단 고정 우선, 최신순으로 조회합니다."
    )
    public List<NoticeItem> getRecentNotices(
            @ToolParam(description = "최대 조회 개수 (기본 5, 최대 20)", required = false) Integer limit
    ) {
        log.info("MCP Tool getRecentNotices called: limit={}", limit);
        return liquorReadRepository.findRecentNotices(limit);
    }
}
