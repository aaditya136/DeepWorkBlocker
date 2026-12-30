package com.deepwork.blocker.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Dynamically detects Instagram Reels and YouTube Shorts screens using both
 * known view IDs and recursive accessibility tree heuristics, while keeping
 * regular Instagram (DMs, feed, profile) and regular YouTube (long-form videos)
 * accessible.
 */
object ShortFormDetector {

    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_YOUTUBE = "com.google.android.youtube"

    private val INSTAGRAM_REELS_VIEW_IDS = listOf(
        "com.instagram.android:id/clips_video_container",
        "com.instagram.android:id/clips_viewer_view_pager",
        "com.instagram.android:id/clips_swipe_refresh_container",
        "com.instagram.android:id/clips_ufi_component",
        "com.instagram.android:id/clips_author_info_container",
        "com.instagram.android:id/clips_caption_component"
    )

    private val INSTAGRAM_REELS_ID_SUBSTRINGS = listOf(
        "clips_viewer",
        "clips_video_container",
        "clips_ufi",
        "clips_swipe_refresh",
        "clips_author_info"
    )

    private val YOUTUBE_SHORTS_VIEW_IDS = listOf(
        "com.google.android.youtube:id/reel_recycler",
        "com.google.android.youtube:id/reel_watch_fragment_root",
        "com.google.android.youtube:id/reel_player_page_container",
        "com.google.android.youtube:id/reel_watch_player",
        "com.google.android.youtube:id/reel_dyn_remix",
        "com.google.android.youtube:id/shorts_pivot_button"
    )

    private val YOUTUBE_SHORTS_ID_SUBSTRINGS = listOf(
        "reel_watch_fragment",
        "reel_player_page",
        "reel_recycler",
        "reel_watch_player",
        "shorts_player",
        "shorts_pivot_button"
    )

    fun isInstagramReelsOpen(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false

        // 1. Fast direct view-ID lookup for active Reels player containers
        for (viewId in INSTAGRAM_REELS_VIEW_IDS) {
            val matches = root.findAccessibilityNodeInfosByViewId(viewId)
            if (!matches.isNullOrEmpty() && matches.any { it.isVisibleToUser }) {
                return true
            }
        }

        // 2. Check if the Reels bottom navigation tab is currently selected
        val clipsTabNodes = root.findAccessibilityNodeInfosByViewId("com.instagram.android:id/clips_tab")
        if (!clipsTabNodes.isNullOrEmpty() && clipsTabNodes.any { it.isSelected && it.isVisibleToUser }) {
            return true
        }

        // 3. Dynamic tree scan fallback for new/A-B-tested Instagram versions
        return scanTree(
            root = root,
            idSubstrings = INSTAGRAM_REELS_ID_SUBSTRINGS,
            selectedTabLabels = setOf("reels"),
            exclusiveContentDescriptions = setOf(
                "reels camera",
                "remix this reel",
                "use audio"
            )
        )
    }

    fun isYouTubeShortsOpen(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false

        // 1. Fast direct view-ID lookup for active Shorts player containers
        for (viewId in YOUTUBE_SHORTS_VIEW_IDS) {
            val matches = root.findAccessibilityNodeInfosByViewId(viewId)
            if (!matches.isNullOrEmpty() && matches.any { it.isVisibleToUser }) {
                return true
            }
        }

        // 2. Dynamic tree scan fallback for new YouTube layouts
        return scanTree(
            root = root,
            idSubstrings = YOUTUBE_SHORTS_ID_SUBSTRINGS,
            selectedTabLabels = setOf("shorts"),
            exclusiveContentDescriptions = setOf(
                "remix this short",
                "shorts player",
                "sound used in this short"
            )
        )
    }

    private fun scanTree(
        root: AccessibilityNodeInfo,
        idSubstrings: List<String>,
        selectedTabLabels: Set<String>,
        exclusiveContentDescriptions: Set<String>,
        maxNodes: Int = 180
    ): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            if (node.isVisibleToUser) {
                val resId = node.viewIdResourceName?.lowercase().orEmpty()
                if (resId.isNotEmpty() && idSubstrings.any { resId.contains(it) }) {
                    return true
                }

                val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                val text = node.text?.toString()?.trim()?.lowercase().orEmpty()

                if (node.isSelected && (desc in selectedTabLabels || text in selectedTabLabels)) {
                    return true
                }

                if (desc.isNotEmpty() && exclusiveContentDescriptions.any { desc.contains(it) }) {
                    return true
                }
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }
}
