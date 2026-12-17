import request from "@/utils/request";

export function getMessageContactsService(userId) {
    return request.get('/message/contacts', {
        params: { userId },
        showErrorAlert: false
    });
}

export function getConversationService(userId, targetId) {
    return request.get('/message/conversation', {
        params: { userId, targetId },
        showErrorAlert: false
    });
}

export function sendMessageService(payload) {
    return request.post('/message/sendMessage', payload, {
        showErrorAlert: false
    });
}

export function markConversationReadService(userId, targetId) {
    return request.post('/message/markRead', null, {
        params: { userId, targetId },
        showErrorAlert: false
    });
}
