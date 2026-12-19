package com.driftify.review.repository.projection;

public interface RatingStats {

    Double getAverageRating();

    Long getReviewCount();
}
