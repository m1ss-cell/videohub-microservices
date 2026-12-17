import request from "@/utils/request";

export function userRegisterService({ username, password }) {
    return request.post('/user/register', new URLSearchParams({ username, password }), { showErrorAlert: false })
}

export function userCaptchaService() {
    return request.get('/user/captcha', { showErrorAlert: false })
}

export function userLoginService({ username, password, captchaId, captchaCode }) {
    return request.post('/user/login', new URLSearchParams({ username, password, captchaId, captchaCode }), { showErrorAlert: false })
}

export function userLogoutService() {
    return request.post('/user/logout', null, { showErrorAlert: false })
}

export function userMeService() {
    return request.get('/user/me', { showErrorAlert: false })
}

export function userGetByUserId(userId, config){
    return request.get('/user/getByUserId?userId='+userId, config)
}

export function userUpdateNicknameService(user){
    return request.put('/user/update',user)
}

export function userChangePasswordService({ username, oldPassword, newPassword }){
    return request.patch('/user/changePassword', { username, oldPassword, newPassword }, { showErrorAlert: false })
}

export function getAllUserService(){
    return request.get('/user/getAllUser')
}

export function resetPwdService(user){
    return request.patch('/user/resetPwd', user, { showErrorAlert: false })
}

export function frozenUserService(userId){
    return request.post('/user/frozenUser?userId='+userId)
}

export function thawUserService(userId){
    return request.post('/user/thawUser?userId='+userId)
}

export function addPermissions(userId,permission){
    return request.post('/user/addPermissions?userId='+userId+'&permission='+permission)
}
export function deletePermissions(userId,permission){
    return request.delete('/user/deletePermissions?userId='+userId+'&permission='+permission)
}


