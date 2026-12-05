package com.liquordb.repository.review;

import com.liquordb.entity.Comment;
import com.liquordb.entity.Liquor;
import com.liquordb.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, Long>, CustomReviewRepository {

    // 리뷰 단건 조회
    @Query("SELECT r FROM Review r " +
            "LEFT JOIN FETCH r.reviewTags rt " +
            "LEFT JOIN FETCH rt.tag " +
            "WHERE r.id = :id AND r.status = :status")
    Optional<Review> findByIdAndStatusWithTags(@Param("id") Long id, @Param("status") Review.ReviewStatus status);

    @Query("SELECT r FROM Review r JOIN FETCH r.user WHERE r.id = :reviewId AND r.status = :status")
    Optional<Review> findByIdAndStatusWithUser(@Param("reviewId") Long reviewId, @Param("status") Review.ReviewStatus status);

    Optional<Review> findByIdAndStatus(Long id, Review.ReviewStatus status);

    // 리뷰 + 주류 조회
    @Query("SELECT r FROM Review r JOIN FETCH r.liquor WHERE r.id = :reviewId AND r.status != :deleted")
    Optional<Review> findByIdWithLiquorAndStatusNot(
            @Param("reviewId") Long reviewId,
            @Param("deleted") Review.ReviewStatus deleted
    );

    // 좋아요 누른 리뷰 개수
    long countByUser_IdAndStatus(UUID userId, Review.ReviewStatus status);

    // 주류 연관 리뷰 soft delete (Bulk Update)
    @Modifying(clearAutomatically = true)
    @Query("""
        UPDATE Review r SET r.status = :deleted, r.deletedAt = :liquorDeletedAt
        WHERE r.liquor = :liquor AND r.status != :deleted
    """)
    void softDeleteReviewsByLiquor(
            @Param("liquor") Liquor liquor,
            @Param("liquorDeletedAt") LocalDateTime liquorDeletedAt,
            @Param("deleted") Review.ReviewStatus deleted
    );

    // 주류 연관 리뷰 restore (Bulk Update)
    @Modifying(clearAutomatically = true)
    @Query("""
         UPDATE Review r SET r.status = :active, r.deletedAt = null
         WHERE r.liquor = :liquor AND r.deletedAt = :deletedAt
    """)
    void restoreReviewsByLiquor(
            @Param("liquor") Liquor liquor,
            @Param("active") Review.ReviewStatus active
    );

    // 좋아요 수 변경
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Review r SET r.likeCount = CASE WHEN r.likeCount + :delta < 0 THEN 0 ELSE r.likeCount + :delta END WHERE r.id = :id")
    void updateLikeCount(@Param("id") Long id, @Param("delta") int delta);

    @Query("SELECT DISTINCT r FROM Review r " +
            "JOIN FETCH r.liquor l " +
            "LEFT JOIN FETCH r.reviewTags rt " +
            "LEFT JOIN FETCH rt.tag " +
            "WHERE r.status = :status AND l.isDeleted = false")
    List<Review> findAllActiveWithLiquorAndTags(@Param("status") Review.ReviewStatus status);

    @Query("SELECT r FROM Review r " +
            "JOIN FETCH r.liquor l " +
            "LEFT JOIN FETCH r.reviewTags rt " +
            "LEFT JOIN FETCH rt.tag " +
            "WHERE r.id = :id AND r.status = :status AND l.isDeleted = false")
    Optional<Review> findByIdActiveWithLiquorAndTags(
            @Param("id") Long id,
            @Param("status") Review.ReviewStatus status
    );

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Review r SET r.user = null WHERE r.user.id IN :userIds")
    void setNullUserByUserIds(@Param("userIds") List<UUID> userIds);
}
