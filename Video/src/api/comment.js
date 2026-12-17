import request from "@/utils/request";

export function addCommentService(comment){
    return request.post('/comment/upload',comment)
}

export function getCheckingCommentsService(){
    return request.get('/comment/getCheckingComments')
}

export function reviewCommentService(commentId){
    return request.put('/comment/review?commentId='+commentId)
}

export function rejectCommentService(commentId){
    return request.put('/comment/reject?commentId='+commentId)
}

export function pinCommentService(commentId, pinned = true){
    return request.put(`/comment/${commentId}/pin`, null, {
        params: { pinned }
    })
}

export function deleteCommentService(commentId){
    return request.delete(`/comment/${commentId}`)
}
