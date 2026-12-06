package com.campusplacement.portal.dto;

/** Result of a like/unlike: the post's new total and the caller's state. */
public record LikeResponse(Long jobId, long likeCount, boolean likedByMe) {
}
