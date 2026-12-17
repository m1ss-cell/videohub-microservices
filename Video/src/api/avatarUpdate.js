import request from "@/utils/request";

export function avatarUpdateService(url, username) {
  return request.patch("/user/updateAvatar", null, {
    params: { avatar: url, username },
  });
}
