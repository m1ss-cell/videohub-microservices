import request from "@/utils/request";

export function videoGetService(excludeIds = [], count = 12){
    const params = { count }
    if (Array.isArray(excludeIds) && excludeIds.length > 0) {
        params.excludeIds = excludeIds.join(',')
    }
    return request.get('/video/getVideo', { params })
}

export function videoGetByIdService(videoId, config){
    return request.get('/video/getVideoById?videoId='+videoId, config)
}

export function videoGetByUserIdService(userId){
    return request.get('/video/getByUserId?userId='+userId)
}

export function commentGetByVideoId(videoId){
    return request.get('/comment/get?videoId='+videoId)
}

export function scrollingGetByVideoId(videoId){
    return request.get('/scrolling/get?videoId='+videoId)
}

export function getVideoCountByVideoId(videoId){
    return request.get('/video/getCountByVideoId?videoId='+videoId)
}

export function uploadVideoService(video){
    return request.post('/video/uploadVideo',video)
}

export function updateVideoService(video){
    return request.put('/video/update', video)
}

export function updateVideoStatusService(videoId, status){
    return request.patch(`/video/${videoId}/status`, null, {
        params: { status }
    })
}

export function deleteVideoService(videoId){
    return request.delete(`/video/${videoId}`)
}

export function prepareVideoHlsService(videoId){
    return request.post(`/video/${videoId}/hls/prepare`, null, {
        showErrorAlert: false
    })
}

export function uploadMediaFileService(file, onUploadProgress){
    const formData = new FormData()
    formData.append('file', file)
    return request.post('/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
        showErrorAlert: false,
        onUploadProgress
    })
}

export function increaseViewCount(videoId){
    return request.post('/video/increaseViewCount?videoId='+videoId)
}

export function videoFeedService({ keyword = '', category = '', sort = 'latest', page = 1, pageSize = 12 } = {}) {
    return request.get('/video/feed', {
        params: { keyword, category, sort, page, pageSize }
    })
}

export function videoRecommendService({ category = '', excludeIds = [], limit = 12 } = {}) {
    const params = { category, limit }
    if (Array.isArray(excludeIds) && excludeIds.length > 0) {
        params.excludeIds = excludeIds.join(',')
    }
    return request.get('/video/recommend', { params })
}

export function videoRelatedService(videoId, limit = 6) {
    return request.get('/video/related', {
        params: { videoId, limit }
    })
}

export function videoFollowingFeedService({ page = 1, pageSize = 12 } = {}) {
    return request.get('/video/followingFeed', {
        params: { page, pageSize },
        showErrorAlert: false
    })
}

export function videoFavoritesService({ page = 1, pageSize = 12 } = {}) {
    return request.get('/video/favorites', {
        params: { page, pageSize },
        showErrorAlert: false
    })
}
