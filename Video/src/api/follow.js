import request from "@/utils/request";

export function followingGetService(userId){
    return request.get('/follow/getFollowing?userId='+userId)
}

export function followerGetService(userId){
    return request.get('/follow/getFollower?userId='+userId)
}

export function unFollowService(followerId,followingId){
    return request.post('/follow/unFollow?followerId='+followerId+'&followingId='+followingId)

}

export function setFollowService(followerId,followingId){
    return request.post('/follow/setFollow?followerId='+followerId+'&followingId='+followingId)
}