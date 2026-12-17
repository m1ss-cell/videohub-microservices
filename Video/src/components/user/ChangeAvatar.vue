<template>
    <el-card class="page-container">
        <template #header>
            <div class="header">
                <span>更换头像</span>
            </div>
        </template>
        <el-row>
            <el-col :span="12">
                <el-upload
                        ref="uploadRef"
                        class="avatar-uploader"
                        :show-file-list="false"
                        :auto-upload="true"
                        action="/api/upload"
                        name="file"
                        :on-success="uploadSuccess"
                >

                    <img v-if="user.avatar" :src="user.avatar" class="avatar" />
                    <img v-else src="@/assets/avatar.jpg" width="350" />
                </el-upload>
                <br />
<!--                <el-button type="primary" :icon="Plus" size="large"  @click="uploadRef.$el.querySelector('input').click()">-->
<!--                    选择图片-->
<!--                </el-button>-->
<!--                <el-button type="success" :icon="Upload" size="large" @click="updateAvatar">-->
<!--                    上传头像-->
<!--                </el-button>-->
                <div class="button-container">
                    <el-button type="primary" :icon="Plus" size="large" @click="uploadRef.$el.querySelector('input').click()">
                        选择图片
                    </el-button>
                    <el-button type="success" :icon="Upload" size="large" @click="updateAvatar">
                        上传头像
                    </el-button>
                </div>
            </el-col>
        </el-row>
    </el-card>
</template>

<script setup>
import {useUserInfoStore} from "@/stores/userInfo";
import {onMounted, ref} from "vue";
import { Plus, Upload } from '@element-plus/icons-vue'
import upload from "@/components/creator/upload.vue";
const user=ref({
    avatar:"",
    username:""
})
const uploadRef=null
const userInfoStore=useUserInfoStore()
function uploadSuccess(result){
    if (result.code !== 0) {
        ElMessage.error(result.message)
        return
    }
    user.value.avatar=result.data
}
import {avatarUpdateService} from "@/api/avatarUpdate";
import {ElMessage} from "element-plus";
import router from "@/router";
async function updateAvatar() {
    await avatarUpdateService(user.value.avatar,user.value.username)
    ElMessage.success('更新成功')
    userInfoStore.setInfo(user.value)
    await router.push('/PersonalInformation')
}
onMounted(()=>{
    user.value=userInfoStore.info
})
</script>

<style lang="scss" scoped>
.avatar-uploader {
    :deep() {
        .avatar {
            width: 278px;
            height: 278px;
            display: block;
        }

        .el-upload {
            border: 1px dashed var(--el-border-color);
            border-radius: 6px;
            cursor: pointer;
            position: relative;
            overflow: hidden;
            transition: var(--el-transition-duration-fast);
        }

        .el-upload:hover {
            border-color: var(--el-color-primary);
        }

        .el-icon.avatar-uploader-icon {
            font-size: 28px;
            color: #8c939d;
            width: 278px;
            height: 278px;
            text-align: center;
        }
    }
}
.upload-container {
    display: flex;
    flex-direction: column;
    align-items: center;
}

.button-container {
    margin-top: 10px; /* 调整按钮之间的垂直间距 */
    display: flex;
    margin-left: 20px;
    //justify-content: space-around; /* 调整按钮之间的水平间距 */
}
</style>
