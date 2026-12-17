/**
 * Imported files among "Your likes", and SoundCloud's like limit.
 *
 * <p>{@code ImportedLikes} is the facade (with {@code LikesFeed}/{@code LikesFeeds} for the live list,
 * {@code LikesPaging} for its page arithmetic, {@code LikeChoices}/{@code LikeChoicesPreferences} for which files are
 * liked, {@code LikeObjects} for the SoundCloud objects that stand for an imported file and {@code LikePlacement}
 * for where it goes among the server likes). {@code LikedFiles} is the set of liked files, {@code LikeHearts} the
 * heart of an imported track and {@code HeartRefresh} redraws it.
 *
 * <p>{@code LikeLimit}, {@code LikeBudget} and {@code LikeLimitBanner} warn before SoundCloud's limit and tell after
 * it. {@code DailyLikeQueue}, {@code LikeQueueState}, {@code QueueWork} and {@code Moment} spread the likes of
 * transferred tracks over the day; {@code SoundCloudLikes} likes through SoundCloud's own toggler.
 */
package com.risound.extension.download.local.likes;
