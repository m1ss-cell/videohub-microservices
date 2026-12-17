import request from "@/utils/request";

export function getCreatorOverviewService(userId, range = "30d") {
  return request.get("/analytics/creator/overview", {
    params: { userId, range },
  });
}

export function getVideoAnalyticsDetailService(videoId, range = "30d") {
  return request.get("/analytics/video/detail", {
    params: { videoId, range },
  });
}

export function getVideoInteractionStatusService(videoId, userId) {
  return request.get("/analytics/video/interaction/status", {
    params: { videoId, userId },
  });
}

export function toggleVideoInteractionService(payload) {
  return request.post("/analytics/video/interaction", payload);
}

export function recordVideoViewService(payload) {
  return request.post("/analytics/video/view", payload, {
    showErrorAlert: false,
  });
}

export function recordWatchProgressService(payload) {
  return request.post("/analytics/video/watch-progress", payload, {
    showErrorAlert: false,
  });
}

export function recordFollowFromVideoService(videoId) {
  return request.post("/analytics/video/follow", null, {
    params: { videoId },
    showErrorAlert: false,
  });
}
