import request from "@/utils/request";

export function getCooperationOptionsService() {
    return request.get("/cooperation/options");
}

export function getCooperationCreatorsService() {
    return request.get("/cooperation/creators");
}

export function createCooperationRequestService(payload) {
    return request.post("/cooperation/create", payload, {
        showErrorAlert: false,
    });
}

export function getMyCooperationRequestsService() {
    return request.get("/cooperation/my");
}

export function updateCooperationStatusService(requestId, status, replyNote = "") {
    return request.put(
        `/cooperation/${requestId}/status`,
        { status, replyNote },
        { showErrorAlert: false }
    );
}
