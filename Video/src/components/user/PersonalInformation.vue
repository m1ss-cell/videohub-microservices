<template>
  <div class="profile-page">
    <!-- 顶部导航栏 -->
    <header class="top-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <div class="brand" @click="goHome" title="返回首页">
            <span class="brand-mark" aria-hidden="true">
              <CaretRight />
            </span>
            <span class="brand-name">VideoHub</span>
          </div>
          <span class="nav-divider" aria-hidden="true"></span>
          <span class="nav-page-title">个人中心</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goHome">
            <ArrowLeft />
            <span>返回首页</span>
          </button>
          <button
            v-if="user.roleId === 1"
            type="button"
            class="nav-btn primary-soft"
            @click="goCreateHome"
          >
            创作中心
          </button>
          <button
            v-if="user.roleId === 3"
            type="button"
            class="nav-btn primary-soft"
            @click="goAdHome"
          >
            广告中心
          </button>
          <button
            v-if="user.roleId === 4"
            type="button"
            class="nav-btn primary-soft"
            @click="goAdminHome"
          >
            管理后台
          </button>
          <button type="button" class="nav-btn" @click="goMessages">
            <ChatDotRound />
            <span>消息</span>
          </button>
          <button type="button" class="nav-btn danger-soft" @click="logout">
            退出登录
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 安全提醒：历史明文迁移账号或管理员重置后的账号需尽快修改密码 -->
      <el-alert
        v-if="user.mustResetPassword"
        type="warning"
        show-icon
        :closable="false"
        title="安全提醒：当前账号密码来自历史迁移或管理员重置，为保障账号安全请尽快修改为新密码。"
        style="margin-bottom: 16px; border-radius: 12px;"
      >
        <template #default>
          <el-button type="warning" size="small" plain style="margin-top: 6px;" @click="openPasswordDialog">
            立即修改密码
          </el-button>
        </template>
      </el-alert>

      <!-- 个人头部名片卡片 -->
      <section class="hero-card">
        <div class="hero-banner" aria-hidden="true"></div>

        <div class="hero-body">
          <div class="identity-row">
            <button
              type="button"
              class="avatar-wrapper"
              title="点击更换头像"
              @click="toChangeAvatar"
            >
              <img
                :src="user.avatar || defaultAvatar"
                alt="用户头像"
                class="hero-avatar"
                @error="onAvatarError"
              />
              <span class="avatar-mask">
                <Camera />
                <span>更换</span>
              </span>
            </button>

            <div class="identity-info">
              <div class="name-line">
                <h1 class="nickname">{{ user.nickname || '未设置昵称' }}</h1>
                <span class="role-badge">{{ roleLabel }}</span>
                <span :class="['status-badge', user.status === 1 ? 'frozen' : 'normal']">
                  {{ user.status === 1 ? '已冻结' : '状态正常' }}
                </span>
              </div>
              <p class="username-line">账号：{{ user.username || '--' }}</p>
            </div>

            <div class="hero-actions">
              <button type="button" class="action-btn secondary" @click="toChangeAvatar">
                <Camera />
                <span>更换头像</span>
              </button>
              <button type="button" class="action-btn secondary" @click="openNicknameDialog">
                <Edit />
                <span>修改昵称</span>
              </button>
              <button type="button" class="action-btn primary" @click="openPasswordDialog">
                <Lock />
                <span>修改密码</span>
              </button>
            </div>
          </div>

          <!-- 统计概览条 -->
          <div class="stats-bar">
            <button
              type="button"
              :class="['stat-item', { active: activeTab === 'following' }]"
              @click="activeTab = 'following'"
            >
              <span class="stat-value">{{ followingList.length }}</span>
              <span class="stat-label">我的关注</span>
            </button>
            <button
              type="button"
              :class="['stat-item', { active: activeTab === 'followers' }]"
              @click="activeTab = 'followers'"
            >
              <span class="stat-value">{{ followerList.length }}</span>
              <span class="stat-label">我的粉丝</span>
            </button>
            <button
              type="button"
              :class="['stat-item', { active: activeTab === 'videos' }]"
              @click="activeTab = 'videos'"
            >
              <span class="stat-value">{{ myVideos.length }}</span>
              <span class="stat-label">发布作品</span>
            </button>
          </div>
        </div>
      </section>

      <!-- 主体双栏内容区 -->
      <div class="content-grid">
        <!-- 左侧：账号信息与安全设置 -->
        <aside class="side-column">
          <section class="panel-card">
            <div class="panel-header">
              <h2 class="panel-title">账号资料</h2>
            </div>

            <dl class="info-list">
              <div class="info-row">
                <dt>用户昵称</dt>
                <dd>
                  <span class="info-value">{{ user.nickname || '未设置' }}</span>
                  <button type="button" class="inline-link" @click="openNicknameDialog">修改</button>
                </dd>
              </div>
              <div class="info-row">
                <dt>登录账号</dt>
                <dd>
                  <span class="info-value mono">{{ user.username || '--' }}</span>
                </dd>
              </div>
              <div class="info-row">
                <dt>账号身份</dt>
                <dd>
                  <span class="info-value">{{ roleLabel }}</span>
                </dd>
              </div>
              <div class="info-row">
                <dt>登录密码</dt>
                <dd>
                  <span class="info-value mono">••••••••</span>
                  <button type="button" class="inline-link" @click="openPasswordDialog">修改</button>
                </dd>
              </div>
            </dl>
          </section>

          <section class="panel-card">
            <div class="panel-header">
              <h2 class="panel-title">快捷入口</h2>
            </div>
            <div class="quick-links">
              <button v-if="user.roleId === 1" type="button" class="quick-link-item" @click="goUpload">
                <span class="quick-icon blue"><VideoCamera /></span>
                <span class="quick-text">
                  <strong>上传新视频</strong>
                  <small>分享你的精彩内容</small>
                </span>
                <ArrowRight class="quick-arrow" />
              </button>

              <button v-if="user.roleId === 1" type="button" class="quick-link-item" @click="goCreateHome">
                <span class="quick-icon indigo"><DataAnalysis /></span>
                <span class="quick-text">
                  <strong>进入创作中心</strong>
                  <small>查看作品数据与评论回复</small>
                </span>
                <ArrowRight class="quick-arrow" />
              </button>

              <button v-if="user.roleId === 3" type="button" class="quick-link-item" @click="goAdHome">
                <span class="quick-icon indigo"><DataAnalysis /></span>
                <span class="quick-text">
                  <strong>进入广告中心</strong>
                  <small>管理广告投放与曝光数据</small>
                </span>
                <ArrowRight class="quick-arrow" />
              </button>

              <button type="button" class="quick-link-item" @click="goMessages">
                <span class="quick-icon teal"><ChatDotRound /></span>
                <span class="quick-text">
                  <strong>消息中心</strong>
                  <small>查看私信与实时互动消息</small>
                </span>
                <ArrowRight class="quick-arrow" />
              </button>
            </div>
          </section>
        </aside>

        <!-- 右侧：社交关系与作品标签区 -->
        <section class="main-column panel-card">
          <div class="tabs-header" role="tablist" aria-label="个人动态分类">
            <button
              type="button"
              role="tab"
              :aria-selected="activeTab === 'following'"
              :class="['tab-btn', { active: activeTab === 'following' }]"
              @click="activeTab = 'following'"
            >
              <span>我的关注</span>
              <span class="tab-count">{{ followingList.length }}</span>
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="activeTab === 'followers'"
              :class="['tab-btn', { active: activeTab === 'followers' }]"
              @click="activeTab = 'followers'"
            >
              <span>我的粉丝</span>
              <span class="tab-count">{{ followerList.length }}</span>
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="activeTab === 'videos'"
              :class="['tab-btn', { active: activeTab === 'videos' }]"
              @click="activeTab = 'videos'"
            >
              <span>我的作品</span>
              <span class="tab-count">{{ myVideos.length }}</span>
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="activeTab === 'favorites'"
              :class="['tab-btn', { active: activeTab === 'favorites' }]"
              @click="activeTab = 'favorites'"
            >
              <span>我的收藏</span>
              <span class="tab-count">{{ myFavorites.length }}</span>
            </button>
          </div>

          <div class="tab-panel">
            <!-- 我的关注 -->
            <template v-if="activeTab === 'following'">
              <div v-if="socialLoading" class="list-skeleton">
                <el-skeleton :rows="4" animated />
              </div>

              <div v-else-if="followingList.length === 0" class="empty-wrap">
                <el-empty description="你还没有关注任何人，去首页发现感兴趣的创作者吧">
                  <el-button type="primary" @click="goHome">去首页逛逛</el-button>
                </el-empty>
              </div>

              <ul v-else class="user-card-list">
                <li
                  v-for="(item, index) in followingList"
                  :key="item.userId || index"
                  class="user-card-item"
                >
                  <img
                    :src="item.avatar || defaultAvatar"
                    :alt="item.nickname"
                    class="item-avatar"
                    @error="onAvatarError"
                  />
                  <div class="item-info">
                    <div class="item-name">{{ item.nickname || '匿名用户' }}</div>
                    <div class="item-sub">@{{ item.username || `ID:${item.userId}` }}</div>
                  </div>
                  <button
                    type="button"
                    class="follow-action-btn unfollow"
                    :disabled="pendingFollowId === item.userId"
                    @click="unFollow(item.userId, index)"
                  >
                    {{ pendingFollowId === item.userId ? '处理中...' : '取消关注' }}
                  </button>
                </li>
              </ul>
            </template>

            <!-- 我的粉丝 -->
            <template v-else-if="activeTab === 'followers'">
              <div v-if="socialLoading" class="list-skeleton">
                <el-skeleton :rows="4" animated />
              </div>

              <div v-else-if="followerList.length === 0" class="empty-wrap">
                <el-empty description="暂时还没有粉丝，多发布优质视频吸引关注吧" />
              </div>

              <ul v-else class="user-card-list">
                <li
                  v-for="(item, index) in followerList"
                  :key="item.userId || index"
                  class="user-card-item"
                >
                  <img
                    :src="item.avatar || defaultAvatar"
                    :alt="item.nickname"
                    class="item-avatar"
                    @error="onAvatarError"
                  />
                  <div class="item-info">
                    <div class="item-name">{{ item.nickname || '匿名用户' }}</div>
                    <div class="item-sub">@{{ item.username || `ID:${item.userId}` }}</div>
                  </div>
                  <span v-if="isFollowingUser(item.userId)" class="mutual-tag">已互关</span>
                  <button
                    v-else
                    type="button"
                    class="follow-action-btn follow-back"
                    :disabled="pendingFollowId === item.userId"
                    @click="followBack(item)"
                  >
                    {{ pendingFollowId === item.userId ? '关注中...' : '回关' }}
                  </button>
                </li>
              </ul>
            </template>

            <!-- 我的作品 -->
            <template v-else-if="activeTab === 'videos'">
              <div v-if="videosLoading" class="list-skeleton">
                <el-skeleton :rows="4" animated />
              </div>

              <div v-else-if="myVideos.length === 0" class="empty-wrap">
                <el-empty description="还没有发布过视频作品">
                  <el-button v-if="user.roleId === 1" type="primary" @click="goUpload">
                    发布第一个视频
                  </el-button>
                </el-empty>
              </div>

              <div v-else class="my-video-grid">
                <article
                  v-for="video in myVideos"
                  :key="video.videoId"
                  class="mini-video-card"
                  @click="goToVideo(video.videoId)"
                >
                  <div class="mini-thumb-wrap">
                    <img
                      :src="video.coverImg || defaultAvatar"
                      :alt="video.title"
                      class="mini-thumb"
                      loading="lazy"
                      @error="onAvatarError"
                    />
                    <span class="mini-play-icon" aria-hidden="true">
                      <CaretRight />
                    </span>
                  </div>
                  <div class="mini-video-body">
                    <h3 class="mini-video-title" :title="video.title">
                      {{ video.title || '未命名视频' }}
                    </h3>
                    <span class="mini-video-date">{{ formatDate(video.uploadTime) }}</span>
                  </div>
                </article>
              </div>
            </template>

            <!-- 我的收藏 -->
            <template v-else-if="activeTab === 'favorites'">
              <div v-if="favoritesLoading" class="list-skeleton">
                <el-skeleton :rows="4" animated />
              </div>

              <div v-else-if="myFavorites.length === 0" class="empty-tab">
                <el-empty description="你还没有收藏过任何视频，去首页逛逛吧" :image-size="72">
                  <el-button type="primary" @click="goHome">去发现视频</el-button>
                </el-empty>
              </div>

              <div v-else class="mini-video-grid">
                <article
                  v-for="video in myFavorites"
                  :key="video.videoId"
                  class="mini-video-card"
                  @click="goToVideo(video.videoId)"
                >
                  <div class="mini-thumb-wrap">
                    <img
                      :src="video.coverImg || defaultAvatar"
                      :alt="video.title"
                      class="mini-thumb"
                      loading="lazy"
                      @error="onAvatarError"
                    />
                    <span class="mini-play-icon" aria-hidden="true">
                      <CaretRight />
                    </span>
                  </div>
                  <div class="mini-video-body">
                    <h3 class="mini-video-title" :title="video.title">
                      {{ video.title || '未命名视频' }}
                    </h3>
                    <span class="mini-video-date">
                      {{ video.uploaderNickname || '创作者' }} · 收藏于 {{ formatDate(video.favoritedAt || video.uploadTime) }}
                    </span>
                  </div>
                </article>
              </div>
            </template>
          </div>
        </section>
      </div>
    </main>

    <!-- 修改昵称弹窗 -->
    <el-dialog
      v-model="nicknameDialogVisible"
      title="修改昵称"
      width="420px"
      :close-on-click-modal="false"
    >
      <el-form @submit.prevent="confirmNicknameInput">
        <el-form-item label="新昵称">
          <el-input
            v-model.trim="nicknameDraft"
            maxlength="20"
            show-word-limit
            placeholder="请输入 1-20 个字符的新昵称"
            clearable
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeNicknameDialog">取消</el-button>
        <el-button type="primary" :loading="savingNickname" @click="confirmNicknameInput">
          保存修改
        </el-button>
      </template>
    </el-dialog>

    <!-- 修改密码弹窗 -->
    <el-dialog
      v-model="passwordDialogVisible"
      title="修改密码"
      width="440px"
      :close-on-click-modal="false"
    >
      <el-form label-position="top" @submit.prevent="confirmPasswordInput">
        <el-form-item label="当前密码">
          <el-input
            v-model="passwordForm.oldPassword"
            type="password"
            show-password
            placeholder="请输入当前登录密码"
          />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input
            v-model="passwordForm.newPassword"
            type="password"
            show-password
            maxlength="20"
            placeholder="请输入 6-20 位新密码"
          />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input
            v-model="passwordForm.confirmPassword"
            type="password"
            show-password
            maxlength="20"
            placeholder="请再次输入新密码"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closePasswordDialog">取消</el-button>
        <el-button type="primary" :loading="savingPassword" @click="confirmPasswordInput">
          确认修改
        </el-button>
      </template>
    </el-dialog>

    <!-- 更换头像弹窗 -->
    <el-dialog
      v-model="avatarDialogVisible"
      title="更换头像"
      width="480px"
      :close-on-click-modal="false"
      @close="closeAvatarDialog"
    >
      <div class="avatar-modal-body">
        <div class="avatar-compare-row">
          <div class="avatar-preview-card">
            <span class="preview-label">当前头像</span>
            <img
              :src="user.avatar || defaultAvatar"
              alt="当前头像"
              class="preview-circle"
              @error="onAvatarError"
            />
          </div>

          <span class="compare-arrow" aria-hidden="true">→</span>

          <div class="avatar-preview-card">
            <span class="preview-label accent">新头像预览</span>
            <div class="preview-circle new-wrap" @click="triggerAvatarFilePick" title="点击选择新图片">
              <img
                v-if="avatarPreviewUrl"
                :src="avatarPreviewUrl"
                alt="新头像预览"
                class="preview-img-fill"
              />
              <div v-else class="preview-placeholder">
                <Camera />
                <span>待选择</span>
              </div>
            </div>
          </div>
        </div>

        <input
          ref="avatarFileInputRef"
          type="file"
          accept="image/jpeg,image/png,image/webp,image/gif"
          class="hidden-file-input"
          @change="onAvatarFileSelected"
        />

        <div
          class="avatar-dropzone"
          @click="triggerAvatarFilePick"
          @dragover.prevent
          @drop.prevent="onAvatarFileDropped"
        >
          <UploadFilled class="dropzone-icon" />
          <div class="dropzone-text">
            <strong>{{ selectedAvatarFile ? selectedAvatarFile.name : '点击选择图片，或将图片拖拽到此处' }}</strong>
            <span>支持 JPG、PNG、WebP、GIF 格式，大小不超过 5MB</span>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="closeAvatarDialog">取消</el-button>
        <el-button
          type="primary"
          :disabled="!selectedAvatarFile"
          :loading="savingAvatar"
          @click="confirmAvatarUpload"
        >
          {{ savingAvatar ? '上传保存中...' : '保存新头像' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  ArrowRight,
  Camera,
  CaretRight,
  ChatDotRound,
  DataAnalysis,
  Edit,
  Lock,
  UploadFilled,
  VideoCamera,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  userChangePasswordService,
  userGetByUserId,
  userLogoutService,
  userUpdateNicknameService,
} from "@/api/user";
import {
  followerGetService,
  followingGetService,
  setFollowService,
  unFollowService,
} from "@/api/follow";
import {
  uploadMediaFileService,
  videoFavoritesService,
  videoGetByUserIdService,
} from "@/api/video";
import { avatarUpdateService } from "@/api/avatarUpdate";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});
const activeTab = ref("following");

const followingList = ref([]);
const followerList = ref([]);
const myVideos = ref([]);
const myFavorites = ref([]);
const socialLoading = ref(true);
const videosLoading = ref(true);
const favoritesLoading = ref(true);
const pendingFollowId = ref(null);

const nicknameDialogVisible = ref(false);
const nicknameDraft = ref("");
const savingNickname = ref(false);

const passwordDialogVisible = ref(false);
const savingPassword = ref(false);
const passwordForm = reactive({
  oldPassword: "",
  newPassword: "",
  confirmPassword: "",
});

const avatarDialogVisible = ref(false);
const savingAvatar = ref(false);
const avatarFileInputRef = ref(null);
const selectedAvatarFile = ref(null);
const avatarPreviewUrl = ref("");

const roleLabel = computed(() => {
  if (user.value.roleId === 3) return "广告主";
  if (user.value.roleId === 4) return "平台管理员";
  return "普通用户";
});

function formatDate(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime);
  return str.length >= 10 ? str.substring(0, 10) : str;
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function isFollowingUser(targetId) {
  return followingList.value.some((item) => item.userId === targetId);
}

function openNicknameDialog() {
  nicknameDraft.value = user.value.nickname || "";
  nicknameDialogVisible.value = true;
}

function closeNicknameDialog() {
  nicknameDialogVisible.value = false;
  nicknameDraft.value = "";
}

async function confirmNicknameInput() {
  const nextNickname = nicknameDraft.value.trim();
  if (!nextNickname) {
    ElMessage.warning("昵称不能为空");
    return;
  }
  savingNickname.value = true;
  try {
    const payload = { ...user.value, nickname: nextNickname };
    await userUpdateNicknameService(payload);
    user.value = payload;
    userInfoStore.setInfo(payload);
    ElMessage.success("昵称修改成功");
    closeNicknameDialog();
  } catch (e) {
    ElMessage.error("昵称修改失败，请稍后重试");
  } finally {
    savingNickname.value = false;
  }
}

function openPasswordDialog() {
  passwordForm.oldPassword = "";
  passwordForm.newPassword = "";
  passwordForm.confirmPassword = "";
  passwordDialogVisible.value = true;
}

function closePasswordDialog() {
  passwordDialogVisible.value = false;
  passwordForm.oldPassword = "";
  passwordForm.newPassword = "";
  passwordForm.confirmPassword = "";
}

async function confirmPasswordInput() {
  if (!passwordForm.oldPassword) {
    ElMessage.warning("请输入当前密码");
    return;
  }
  if (passwordForm.newPassword.length < 6 || passwordForm.newPassword.length > 20) {
    ElMessage.warning("新密码长度需在 6 到 20 个字符之间");
    return;
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning("两次输入的新密码不一致");
    return;
  }

  savingPassword.value = true;
  try {
    const result = await userChangePasswordService({
      username: user.value.username,
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    });
    if (result?.code !== 0) {
      ElMessage.error(result?.message || "密码修改失败，请检查当前密码是否正确");
      return;
    }
    const updatedUser = { ...user.value, mustResetPassword: false };
    delete updatedUser.password;
    user.value = updatedUser;
    userInfoStore.setInfo(updatedUser);
    sessionStorage.setItem("user", JSON.stringify(updatedUser));
    ElMessage.success("密码修改成功");
    closePasswordDialog();
  } catch (e) {
    ElMessage.error("密码修改失败，请稍后重试");
  } finally {
    savingPassword.value = false;
  }
}

async function fetchUsersByIds(ids) {
  const uniqueIds = [...new Set((ids || []).filter((id) => id != null))];
  if (uniqueIds.length === 0) return [];
  const results = await Promise.allSettled(
    uniqueIds.map((id) => userGetByUserId(id))
  );
  return results
    .filter((r) => r.status === "fulfilled" && r.value?.data)
    .map((r) => r.value.data);
}

async function loadSocialLists(userId) {
  socialLoading.value = true;
  try {
    const [followingRes, followerRes] = await Promise.all([
      followingGetService(userId),
      followerGetService(userId),
    ]);
    const [followings, followers] = await Promise.all([
      fetchUsersByIds(followingRes?.data),
      fetchUsersByIds(followerRes?.data),
    ]);
    followingList.value = followings;
    followerList.value = followers;
  } catch (e) {
    followingList.value = [];
    followerList.value = [];
  } finally {
    socialLoading.value = false;
  }
}

async function loadMyVideos(userId) {
  videosLoading.value = true;
  try {
    const res = await videoGetByUserIdService(userId);
    myVideos.value = Array.isArray(res?.data) ? res.data : [];
  } catch (e) {
    myVideos.value = [];
  } finally {
    videosLoading.value = false;
  }
}

async function unFollow(followingId, index) {
  if (!followingId || pendingFollowId.value != null) return;
  pendingFollowId.value = followingId;
  try {
    await unFollowService(user.value.userId, followingId);
    followingList.value.splice(index, 1);
    ElMessage.success("已取消关注");
  } catch (e) {
    ElMessage.error("取消关注失败，请稍后重试");
  } finally {
    pendingFollowId.value = null;
  }
}

async function followBack(targetUser) {
  if (!targetUser?.userId || pendingFollowId.value != null) return;
  pendingFollowId.value = targetUser.userId;
  try {
    await setFollowService(user.value.userId, targetUser.userId);
    if (!isFollowingUser(targetUser.userId)) {
      followingList.value.unshift(targetUser);
    }
    ElMessage.success(`已关注 ${targetUser.nickname || "该用户"}`);
  } catch (e) {
    ElMessage.error("关注失败，请稍后重试");
  } finally {
    pendingFollowId.value = null;
  }
}

function clearAvatarSelection() {
  if (avatarPreviewUrl.value) {
    URL.revokeObjectURL(avatarPreviewUrl.value);
    avatarPreviewUrl.value = "";
  }
  selectedAvatarFile.value = null;
  if (avatarFileInputRef.value) {
    avatarFileInputRef.value.value = "";
  }
}

function toChangeAvatar() {
  clearAvatarSelection();
  avatarDialogVisible.value = true;
}

function closeAvatarDialog() {
  avatarDialogVisible.value = false;
  clearAvatarSelection();
}

function triggerAvatarFilePick() {
  avatarFileInputRef.value?.click();
}

function acceptAvatarFile(file) {
  if (!file) return;
  const allowed = ["image/jpeg", "image/png", "image/webp", "image/gif"];
  if (!allowed.includes(file.type)) {
    ElMessage.warning("请选择 JPG、PNG、WebP 或 GIF 格式的图片");
    return;
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning("头像图片大小不能超过 5MB");
    return;
  }
  clearAvatarSelection();
  selectedAvatarFile.value = file;
  avatarPreviewUrl.value = URL.createObjectURL(file);
}

function onAvatarFileSelected(event) {
  const file = event?.target?.files?.[0];
  acceptAvatarFile(file);
}

function onAvatarFileDropped(event) {
  const file = event?.dataTransfer?.files?.[0];
  acceptAvatarFile(file);
}

async function confirmAvatarUpload() {
  if (!selectedAvatarFile.value || savingAvatar.value) return;
  savingAvatar.value = true;
  try {
    const uploadRes = await uploadMediaFileService(selectedAvatarFile.value);
    if (uploadRes?.code !== 0 || !uploadRes?.data) {
      ElMessage.error(uploadRes?.message || "头像上传失败，请稍后重试");
      return;
    }
    const updateRes = await avatarUpdateService(uploadRes.data, user.value.username);
    if (updateRes?.code !== 0) {
      ElMessage.error(updateRes?.message || "保存头像失败，请稍后重试");
      return;
    }
    const latestRes = await userGetByUserId(user.value.userId, { showErrorAlert: false });
    const nextUser = latestRes?.data
      ? { ...user.value, ...latestRes.data }
      : { ...user.value, avatar: uploadRes.data };
    user.value = nextUser;
    userInfoStore.setInfo(nextUser);
    sessionStorage.setItem("user", JSON.stringify(nextUser));
    ElMessage.success("头像更新成功");
    closeAvatarDialog();
  } catch (e) {
    ElMessage.error("头像上传失败，请检查网络后重试");
  } finally {
    savingAvatar.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goCreateHome() {
  router.push("/CreatHome");
}

function goUpload() {
  router.push("/upload");
}

function goAdHome() {
  router.push("/Advertiser");
}

function goAdminHome() {
  router.push("/adminHome");
}

function goMessages() {
  window.open("/im", "_blank");
}

function goToVideo(videoId) {
  if (!videoId) return;
  window.open(`/Videopage?videoId=${videoId}`, "_blank");
}

async function logout() {
  try {
    await userLogoutService();
  } catch {
    // 即使后端会话已过期也清理本地状态
  }
  userInfoStore.removeInfo();
  router.push("/");
}

onMounted(async () => {
  const stored = userInfoStore.info || {};
  user.value = { ...stored };

  if (!user.value.userId) {
    socialLoading.value = false;
    videosLoading.value = false;
    return;
  }

  // 同步一次最新用户资料（头像、昵称、角色等）
  try {
    const latestRes = await userGetByUserId(user.value.userId, { showErrorAlert: false });
    if (latestRes?.data) {
      user.value = { ...user.value, ...latestRes.data };
      userInfoStore.setInfo(user.value);
    }
  } catch (e) {
    // 沿用本地缓存资料
  }

async function loadMyFavorites() {
  favoritesLoading.value = true;
  try {
    const res = await videoFavoritesService({ page: 1, pageSize: 48 });
    myFavorites.value = Array.isArray(res?.data?.items) ? res.data.items : [];
  } catch (e) {
    myFavorites.value = [];
  } finally {
    favoritesLoading.value = false;
  }
}

  loadSocialLists(user.value.userId);
  loadMyVideos(user.value.userId);
  loadMyFavorites();

  if (route.query.forceReset === "1" && user.value.mustResetPassword) {
    openPasswordDialog();
  } else if (route.query.openAvatar === "1") {
    toChangeAvatar();
  }
});
</script>

<style scoped>
.avatar-modal-body {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.avatar-compare-row {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 26px;
  padding: 16px 12px;
  border-radius: 14px;
  background: #f6f8fd;
  border: 1px solid #e6ecf6;
}

.avatar-preview-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.preview-label {
  font-size: 12.5px;
  font-weight: 650;
  color: #64748b;
}

.preview-label.accent {
  color: #254ecb;
}

.preview-circle {
  width: 108px;
  height: 108px;
  border-radius: 50%;
  object-fit: cover;
  border: 3px solid #fff;
  box-shadow: 0 6px 18px rgba(23, 34, 58, 0.1);
  background: #e9eef7;
  overflow: hidden;
}

.preview-circle.new-wrap {
  border: 2px dashed #93b0fa;
  background: #eef3ff;
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: border-color 0.18s ease, transform 0.18s ease;
}

.preview-circle.new-wrap:hover {
  border-color: #315fea;
  transform: scale(1.03);
}

.preview-img-fill {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.preview-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: #5b79d6;
  font-size: 12px;
  font-weight: 600;
}

.preview-placeholder svg {
  width: 22px;
  height: 22px;
}

.compare-arrow {
  font-size: 20px;
  font-weight: 700;
  color: #94a3b8;
  margin-top: 20px;
}

.hidden-file-input {
  display: none;
}

.avatar-dropzone {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border-radius: 12px;
  border: 1.5px dashed #cbd6ea;
  background: #fbfcff;
  cursor: pointer;
  transition: all 0.18s ease;
}

.avatar-dropzone:hover {
  border-color: #315fea;
  background: #f3f7ff;
}

.dropzone-icon {
  width: 30px;
  height: 30px;
  color: #315fea;
  flex-shrink: 0;
}

.dropzone-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.dropzone-text strong {
  font-size: 13.5px;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dropzone-text span {
  font-size: 12px;
  color: #7c8aa5;
}

.profile-page,
.profile-page * {
  box-sizing: border-box;
}

.profile-page {
  min-height: 100vh;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

/* 顶部导航栏 */
.top-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #e3e9f4;
}

.nav-inner {
  max-width: 1160px;
  margin: 0 auto;
  padding: 12px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.nav-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  cursor: pointer;
  user-select: none;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
  box-shadow: 0 4px 12px rgba(49, 95, 234, 0.25);
}

.brand-mark svg {
  width: 20px;
  height: 20px;
}

.brand-name {
  font-size: 19px;
  font-weight: 750;
  letter-spacing: -0.03em;
  color: #17223a;
}

.nav-divider {
  width: 1px;
  height: 18px;
  background: #d8e0ee;
}

.nav-page-title {
  font-size: 14px;
  font-weight: 600;
  color: #5b6b88;
}

.nav-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.nav-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #3f4f6b;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.nav-btn svg {
  width: 15px;
  height: 15px;
}

.nav-btn:hover {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f4f7ff;
}

.nav-btn.primary-soft {
  background: #eef3ff;
  border-color: #d5e0fa;
  color: #254ecb;
}

.nav-btn.primary-soft:hover {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.nav-btn.danger-soft {
  color: #c93b4b;
  border-color: #f3d4d8;
  background: #fff7f8;
}

.nav-btn.danger-soft:hover {
  background: #e14455;
  border-color: #e14455;
  color: #fff;
}

/* 主体容器 */
.main-content {
  max-width: 1160px;
  margin: 0 auto;
  padding: 24px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 22px;
}

/* 头部个人名片卡 */
.hero-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 8px 24px rgba(23, 34, 58, 0.05);
}

.hero-banner {
  height: 128px;
  background:
    radial-gradient(circle at 18% 30%, rgba(92, 138, 255, 0.42), transparent 48%),
    radial-gradient(circle at 82% 25%, rgba(49, 95, 234, 0.45), transparent 52%),
    linear-gradient(125deg, #0f1b33 0%, #1d356b 55%, #284b99 100%);
}

.hero-body {
  padding: 0 28px 22px;
}

.identity-row {
  display: flex;
  align-items: flex-end;
  gap: 20px;
  margin-top: -46px;
  flex-wrap: wrap;
}

.avatar-wrapper {
  position: relative;
  width: 96px;
  height: 96px;
  padding: 0;
  border-radius: 50%;
  border: 4px solid #fff;
  background: #fff;
  overflow: hidden;
  cursor: pointer;
  flex-shrink: 0;
  box-shadow: 0 8px 20px rgba(15, 27, 51, 0.16);
}

.hero-avatar {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.avatar-mask {
  position: absolute;
  inset: 0;
  background: rgba(12, 20, 38, 0.62);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  font-size: 12px;
  font-weight: 600;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.avatar-mask svg {
  width: 18px;
  height: 18px;
}

.avatar-wrapper:hover .avatar-mask {
  opacity: 1;
}

.identity-info {
  flex: 1;
  min-width: 220px;
  padding-top: 52px;
}

.name-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.nickname {
  margin: 0;
  font-size: 24px;
  font-weight: 750;
  color: #17223a;
  letter-spacing: -0.02em;
}

.role-badge {
  font-size: 12px;
  font-weight: 600;
  color: #254ecb;
  background: #eef3ff;
  border: 1px solid #d5e0fa;
  padding: 3px 10px;
  border-radius: 999px;
}

.status-badge {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
}

.status-badge.normal {
  color: #16794c;
  background: #eaf8f0;
  border: 1px solid #c7ecd7;
}

.status-badge.frozen {
  color: #c93b4b;
  background: #fff0f2;
  border: 1px solid #f7cdd2;
}

.username-line {
  margin: 6px 0 0;
  font-size: 13.5px;
  color: #6b7a99;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 52px;
  flex-wrap: wrap;
}

.action-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 9px 16px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.action-btn svg {
  width: 15px;
  height: 15px;
}

.action-btn.secondary {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #364561;
}

.action-btn.secondary:hover {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f5f8ff;
}

.action-btn.primary {
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
}

.action-btn.primary:hover {
  background: #254ecb;
  border-color: #254ecb;
}

/* 统计条 */
.stats-bar {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid #eef2f8;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 180px));
  gap: 12px;
}

.stat-item {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 10px 14px;
  border-radius: 12px;
  border: 1px solid transparent;
  background: #f7f9fd;
  cursor: pointer;
  transition: all 0.18s ease;
}

.stat-item:hover {
  background: #eff4ff;
  border-color: #d5e0fa;
}

.stat-item.active {
  background: #eef3ff;
  border-color: #bfd1fb;
}

.stat-value {
  font-size: 22px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.stat-item.active .stat-value {
  color: #254ecb;
}

.stat-label {
  font-size: 12.5px;
  font-weight: 600;
  color: #64748b;
}

/* 双栏内容区 */
.content-grid {
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  gap: 22px;
  align-items: start;
}

.side-column {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  box-shadow: 0 4px 16px rgba(23, 34, 58, 0.04);
  overflow: hidden;
}

.panel-header {
  padding: 18px 20px 14px;
  border-bottom: 1px solid #f0f3f9;
}

.panel-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: #17223a;
}

/* 左侧账号资料 */
.info-list {
  margin: 0;
  padding: 6px 20px 16px;
}

.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid #f2f5fa;
}

.info-row:last-child {
  border-bottom: none;
}

.info-row dt {
  font-size: 13.5px;
  color: #6b7a99;
  flex-shrink: 0;
}

.info-row dd {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.info-value {
  font-size: 14px;
  font-weight: 600;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.info-value.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

.inline-link {
  border: none;
  background: transparent;
  color: #315fea;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  padding: 2px 4px;
  flex-shrink: 0;
}

.inline-link:hover {
  text-decoration: underline;
}

/* 快捷入口 */
.quick-links {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.quick-link-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 12px;
  border: 1px solid transparent;
  background: #f8faff;
  text-align: left;
  cursor: pointer;
  transition: all 0.18s ease;
}

.quick-link-item:hover {
  background: #eef3ff;
  border-color: #d5e0fa;
}

.quick-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.quick-icon svg {
  width: 19px;
  height: 19px;
}

.quick-icon.blue {
  background: #e6eeff;
  color: #254ecb;
}

.quick-icon.indigo {
  background: #ede9fe;
  color: #5b3df5;
}

.quick-icon.teal {
  background: #e6f7f4;
  color: #0e8a74;
}

.quick-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.quick-text strong {
  font-size: 14px;
  color: #17223a;
}

.quick-text small {
  font-size: 12px;
  color: #6b7a99;
}

.quick-arrow {
  width: 16px;
  height: 16px;
  color: #8b98b2;
  transition: transform 0.18s ease, color 0.18s ease;
}

.quick-link-item:hover .quick-arrow {
  color: #315fea;
  transform: translateX(3px);
}

/* 右侧标签页 */
.tabs-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 20px;
  border-bottom: 1px solid #f0f3f9;
  flex-wrap: wrap;
}

.tab-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 8px 16px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: transparent;
  color: #5b6b88;
  font-size: 14px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.18s ease;
}

.tab-btn:hover {
  background: #f4f7fc;
  color: #17223a;
}

.tab-btn.active {
  background: #eef3ff;
  border-color: #d5e0fa;
  color: #254ecb;
}

.tab-count {
  font-size: 12px;
  font-weight: 700;
  padding: 1px 7px;
  border-radius: 999px;
  background: #e9eef7;
  color: #4c5a73;
}

.tab-btn.active .tab-count {
  background: #315fea;
  color: #fff;
}

.tab-panel {
  padding: 20px;
  min-height: 360px;
}

.list-skeleton {
  padding: 8px 4px;
}

.empty-wrap {
  padding: 24px 0;
}

/* 关注 / 粉丝列表 */
.user-card-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.user-card-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 14px;
  border: 1px solid #e9eef7;
  background: #fbfcff;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

.user-card-item:hover {
  border-color: #cbd9fa;
  box-shadow: 0 6px 16px rgba(23, 34, 58, 0.05);
}

.item-avatar {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.item-info {
  flex: 1;
  min-width: 0;
}

.item-name {
  font-size: 14.5px;
  font-weight: 650;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-sub {
  margin-top: 3px;
  font-size: 12px;
  color: #7c8aa5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.follow-action-btn {
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.18s ease;
}

.follow-action-btn.unfollow {
  border: 1px solid #e2e8f4;
  background: #fff;
  color: #5b6b88;
}

.follow-action-btn.unfollow:hover:not(:disabled) {
  border-color: #f3c4ca;
  background: #fff3f4;
  color: #c93b4b;
}

.follow-action-btn.follow-back {
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
}

.follow-action-btn.follow-back:hover:not(:disabled) {
  background: #254ecb;
}

.follow-action-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.mutual-tag {
  font-size: 12px;
  font-weight: 600;
  color: #16794c;
  background: #eaf8f0;
  border: 1px solid #c7ecd7;
  padding: 4px 10px;
  border-radius: 999px;
  flex-shrink: 0;
}

/* 我的作品网格 */
.my-video-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.mini-video-card {
  border: 1px solid #e6ecf5;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.mini-video-card:hover {
  transform: translateY(-3px);
  border-color: #c2d2fa;
  box-shadow: 0 10px 22px rgba(23, 34, 58, 0.08);
}

.mini-thumb-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #17223a;
  overflow: hidden;
}

.mini-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
}

.mini-video-card:hover .mini-thumb {
  transform: scale(1.05);
}

.mini-play-icon {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(12, 20, 38, 0.32);
  color: #fff;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.mini-play-icon svg {
  width: 28px;
  height: 28px;
}

.mini-video-card:hover .mini-play-icon {
  opacity: 1;
}

.mini-video-body {
  padding: 10px 12px 12px;
}

.mini-video-title {
  margin: 0;
  font-size: 13.5px;
  font-weight: 650;
  line-height: 1.4;
  color: #17223a;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.8em;
}

.mini-video-date {
  display: block;
  margin-top: 6px;
  font-size: 12px;
  color: #7c8aa5;
}

/* 响应式 */
@media (max-width: 960px) {
  .content-grid {
    grid-template-columns: 1fr;
  }

  .my-video-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .nav-inner {
    padding: 10px 16px;
  }

  .main-content {
    padding: 16px 16px 40px;
  }

  .hero-body {
    padding: 0 18px 18px;
  }

  .identity-info,
  .hero-actions {
    padding-top: 8px;
  }

  .stats-bar {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .user-card-list,
  .my-video-grid {
    grid-template-columns: 1fr;
  }
}
</style>
