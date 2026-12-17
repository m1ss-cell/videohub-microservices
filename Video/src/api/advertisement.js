import request from "@/utils/request";

export function advertisementUploadService(advertisement) {
  return request.post("/advertisement/uploadAdvertisement", advertisement, {
    showErrorAlert: false,
  });
}

export function advertisementGetByUserIdService(userId) {
  return request.get("/advertisement/getAdvertisementByUserId", {
    params: userId ? { userId } : {},
  });
}

export function advertisementGetRandomService() {
  return request.get("/advertisement/getRandomAdvertisement");
}

export function advertisementGetRandomListService(count = 3) {
  return request.get("/advertisement/getRandomAdvertisements", {
    params: { count },
    showErrorAlert: false,
  });
}

export function adImpressionService(advertisementId, visitorKey) {
  return request.post(
    "/advertisement/impression",
    { advertisementId, visitorKey },
    { showErrorAlert: false }
  );
}

export function adClickService(advertisementId, visitorKey) {
  return request.post(
    "/advertisement/click",
    { advertisementId, visitorKey },
    { showErrorAlert: false }
  );
}

export function addViewCountService(advertisementId) {
  return adClickService(advertisementId);
}

export function advertisementUpdateStatusService(advertisementId, status) {
  return request.post(
    "/advertisement/status",
    { advertisementId, status },
    { showErrorAlert: false }
  );
}

export function advertisementAnalyticsService({ advertisementId, range = "30d" } = {}) {
  const params = { range };
  if (advertisementId) {
    params.advertisementId = advertisementId;
  }
  return request.get("/advertisement/analytics", { params });
}

export function advertisementGetPendingService() {
  return request.get("/advertisement/pending");
}

export function advertisementReviewService(advertisementId, approved) {
  return request.post("/advertisement/review", null, {
    params: { advertisementId, approved },
    showErrorAlert: false,
  });
}
