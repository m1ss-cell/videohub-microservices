import request from "@/utils/request";

export function addScrollingService(scrolling){
    return request.post('/scrolling/upload',scrolling)
}

export function getReviewedScrollingService(){
    return request.get('/scrolling/getReviewed')
}

export function reviewScrollingService(scrollingId){
    return request.post('/scrolling/review?scrollingId='+scrollingId)
}
export function rejectScrollingService(scrollingId){
    return request.post('/scrolling/reject?scrollingId='+scrollingId)
}