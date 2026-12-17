<template>
  <div class="watch-page">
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
          <span class="nav-page-title">视频播放</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goHome">
            <ArrowLeft />
            <span>返回首页</span>
          </button>
          <button v-if="user.roleId === 1" type="button" class="nav-btn primary-soft" @click="goCreateHome">
            创作中心
          </button>
          <button type="button" class="user-pill" @click="goProfile" title="个人中心">
            <img
              :src="user.avatar || defaultAvatar"
              alt="用户头像"
              class="nav-avatar"
              @error="onAvatarError"
            />
            <span class="nav-nickname">{{ user.nickname || '个人中心' }}</span>
          </button>
        </div>
      </div>
    </header>

    <main class="watch-layout">
      <!-- 左侧主播放与评论区 -->
      <div class="primary-column">
        <!-- 视频标题与元信息 -->
        <header class="video-header">
          <h1 class="video-title">{{ video.title || '正在加载视频...' }}</h1>
          <div class="video-meta-bar">
            <span class="meta-item">
              <View />
              <span>{{ formatCount(interactionStats.viewCount) }} 次播放</span>
            </span>
            <span v-if="video.uploadTime" class="meta-item">
              <Clock />
              <span>发布于 {{ formatDateTime(video.uploadTime) }}</span>
            </span>
            <span class="meta-item">
              <ChatDotSquare />
              <span>{{ totalCommentCount }} 条评论</span>
            </span>
            <span class="meta-item">
              <MagicStick />
              <span>{{ allScrollings.length }} 条弹幕</span>
            </span>
          </div>
        </header>

        <!-- 影院播放器 + 多码率 HLS 画质切换 + 弹幕层 + 弹幕发送条 -->
        <section class="player-card">
          <div ref="playerBoxRef" class="video-stage">
            <div ref="vjsHostRef" class="vjs-host"></div>
            <canvas
              v-show="danmuEnabled"
              id="myCanvas"
              class="danmu-canvas"
            ></canvas>

            <!-- 浮层画质切换条（按高清视频权限开放 1080P HLS） -->
            <div class="stage-quality-pill">
              <span
                v-if="video.hlsStatus === 'READY'"
                class="hls-status-tag ready"
                title="FFmpeg HLS 多码率流已就绪"
              >
                HLS
              </span>
              <span
                v-else-if="video.hlsStatus === 'PROCESSING' || video.hlsStatus === 'NONE'"
                class="hls-status-tag processing"
                title="正在生成 480P/1080P HLS 切片"
              >
                HLS 切片中
              </span>
              <button
                type="button"
                :class="[
                  'quality-opt-btn',
                  { active: currentQuality === '1080p', locked: !hasHdPermission },
                ]"
                :title="hasHdPermission ? '切换至 1080P 高清 HLS 流' : '需开通高清视频观看权限'"
                @click="selectQuality('1080p')"
              >
                <span>1080P 高清</span>
                <span v-if="hasHdPermission" class="q-badge hd">HD</span>
                <span v-else class="q-badge lock">需权限</span>
              </button>
              <button
                type="button"
                :class="['quality-opt-btn', { active: currentQuality === '480p' }]"
                title="切换至 480P 标清 HLS 流"
                @click="selectQuality('480p')"
              >
                <span>480P 标清</span>
              </button>
            </div>
          </div>

          <!-- 一体化弹幕控制与发送栏 -->
          <div class="danmu-bar">
            <div class="danmu-status">
              <span class="danmu-count-text">已装填 {{ allScrollings.length }} 条弹幕</span>
              <button
                type="button"
                :class="['danmu-toggle', { active: danmuEnabled }]"
                @click="danmuEnabled = !danmuEnabled"
              >
                {{ danmuEnabled ? '弹幕开' : '弹幕关' }}
              </button>
            </div>

            <form class="danmu-form" @submit.prevent="addScrolling">
              <div v-if="showColor" class="color-picker-wrap" title="选择弹幕颜色">
                <el-color-picker v-model="newScrolling.color" size="small" />
              </div>
              <input
                v-model.trim="newScrolling.content"
                type="text"
                class="danmu-input"
                maxlength="60"
                placeholder="发个友善的弹幕见证当下..."
              />
              <button
                type="submit"
                class="danmu-submit-btn"
                :disabled="sendingDanmu"
              >
                {{ sendingDanmu ? '发送中...' : '发送弹幕' }}
              </button>
            </form>
          </div>
          <!-- 一体化互动操作栏（点赞 / 收藏 / 分享） -->
          <div class="interaction-bar">
            <button
              type="button"
              :class="['interact-btn', { active: interactionStats.liked }]"
              :disabled="interactionBusy"
              @click="handleInteraction('LIKE')"
            >
              <Pointer />
              <span>{{ interactionStats.liked ? '已点赞' : '点赞' }}</span>
              <span class="interact-count">{{ formatCount(interactionStats.likeCount) }}</span>
            </button>
            <button
              type="button"
              :class="['interact-btn star', { active: interactionStats.favorited }]"
              :disabled="interactionBusy"
              @click="handleInteraction('FAVORITE')"
            >
              <Star />
              <span>{{ interactionStats.favorited ? '已收藏' : '收藏' }}</span>
              <span class="interact-count">{{ formatCount(interactionStats.favoriteCount) }}</span>
            </button>
            <button
              type="button"
              class="interact-btn"
              :disabled="interactionBusy"
              @click="handleInteraction('SHARE')"
            >
              <Share />
              <span>分享</span>
              <span class="interact-count">{{ formatCount(interactionStats.shareCount) }}</span>
            </button>

            <div class="bar-quality-group">
              <span class="bar-quality-label">画质：</span>
              <button
                type="button"
                :class="[
                  'bar-quality-btn',
                  { active: currentQuality === '1080p', locked: !hasHdPermission },
                ]"
                @click="selectQuality('1080p')"
              >
                <span>1080P</span>
                <small v-if="!hasHdPermission">🔒</small>
              </button>
              <button
                type="button"
                :class="['bar-quality-btn', { active: currentQuality === '480p' }]"
                @click="selectQuality('480p')"
              >
                480P
              </button>
            </div>
          </div>
        </section>

        <!-- 视频简介卡片 -->
        <section v-if="video.description" class="panel-card desc-card">
          <h2 class="panel-subtitle">视频简介</h2>
          <p class="video-desc-text">{{ video.description }}</p>
        </section>

        <!-- 评论区 -->
        <section class="panel-card comments-card">
          <div class="comments-header">
            <h2 class="panel-title">评论区</h2>
            <span class="count-pill">{{ totalCommentCount }}</span>
          </div>

          <!-- 发表评论输入框 -->
          <form class="comment-composer" @submit.prevent="addComment">
            <img
              :src="user.avatar || defaultAvatar"
              alt="我的头像"
              class="composer-avatar"
              @error="onAvatarError"
            />
            <div class="composer-body">
              <textarea
                v-model.trim="newComment.content"
                class="composer-textarea"
                rows="2"
                maxlength="500"
                placeholder="写下你的看法，友善交流..."
                @keydown.ctrl.enter="addComment"
              ></textarea>
              <div class="composer-footer">
                <span class="composer-tip">支持 Ctrl + Enter 快捷发送</span>
                <button
                  type="submit"
                  class="primary-btn"
                  :disabled="submittingComment"
                >
                  {{ submittingComment ? '发布中...' : '发表评论' }}
                </button>
              </div>
            </div>
          </form>

          <!-- 评论列表 -->
          <div v-if="pageLoading" class="comments-skeleton">
            <el-skeleton :rows="4" animated />
          </div>

          <div v-else-if="comments.length === 0" class="empty-comments">
            <el-empty description="还没有评论，快来抢占沙发吧" :image-size="72" />
          </div>

          <ul v-else class="comment-list">
            <li
              v-for="comment in comments"
              :key="comment.commentId"
              :class="['comment-item', { 'is-pinned': comment.isPinned }]"
            >
              <img
                :src="comment.user?.avatar || defaultAvatar"
                :alt="comment.user?.nickname"
                class="comment-avatar"
                @error="onAvatarError"
              />
              <div class="comment-main">
                <div class="comment-top">
                  <span v-if="comment.isPinned" class="pin-tag">UP主置顶</span>
                  <span class="comment-author">
                    {{ comment.user?.nickname || '匿名用户' }}
                  </span>
                  <span
                    v-if="comment.userId === uploader.userId"
                    class="up-tag"
                  >
                    UP主
                  </span>
                  <span class="comment-time">
                    {{ formatDateTime(comment.createTime) }}
                  </span>
                </div>

                <p class="comment-body-text">{{ comment.content }}</p>

                <div class="comment-actions">
                  <button
                    type="button"
                    class="reply-trigger"
                    @click="replyToComment(comment)"
                  >
                    <ChatLineRound />
                    <span>回复</span>
                  </button>
                </div>

                <!-- 子回复列表 -->
                <ul
                  v-if="comment.childComment && comment.childComment.length > 0"
                  class="reply-list"
                >
                  <li
                    v-for="reply in comment.childComment"
                    :key="reply.commentId"
                    class="reply-item"
                  >
                    <img
                      :src="reply.user?.avatar || defaultAvatar"
                      :alt="reply.user?.nickname"
                      class="reply-avatar"
                      @error="onAvatarError"
                    />
                    <div class="reply-main">
                      <div class="comment-top">
                        <span class="comment-author">
                          {{ reply.user?.nickname || '匿名用户' }}
                        </span>
                        <span
                          v-if="reply.userId === uploader.userId"
                          class="up-tag"
                        >
                          UP主
                        </span>
                        <span class="comment-time">
                          {{ formatDateTime(reply.createTime) }}
                        </span>
                      </div>
                      <p class="comment-body-text">{{ reply.content }}</p>
                    </div>
                  </li>
                </ul>
              </div>
            </li>
          </ul>
        </section>
      </div>

      <!-- 右侧信息与推荐栏 -->
      <aside class="side-column">
        <!-- 创作者卡片 -->
        <section class="panel-card uploader-card">
          <div class="uploader-row">
            <img
              :src="uploader.avatar || defaultAvatar"
              :alt="uploader.nickname"
              class="uploader-avatar"
              @error="onAvatarError"
            />
            <div class="uploader-meta">
              <div class="uploader-name">{{ uploader.nickname || '创作者' }}</div>
              <div class="uploader-sub">@{{ uploader.username || '--' }}</div>
            </div>
          </div>

          <div class="uploader-action">
            <template v-if="flag">
              <button
                v-if="!isFollowing"
                type="button"
                class="follow-btn primary"
                :disabled="followLoading"
                @click="setFollow"
              >
                <Plus />
                <span>{{ followLoading ? '关注中...' : '关注创作者' }}</span>
              </button>
              <button
                v-else
                type="button"
                class="follow-btn following"
                :disabled="followLoading"
                @click="unFollow"
              >
                <Check />
                <span>{{ followLoading ? '处理中...' : '已关注' }}</span>
              </button>
            </template>
            <span v-else class="self-badge">这是你发布的视频</span>
          </div>
        </section>

        <!-- 弹幕列表 -->
        <section class="panel-card danmu-list-card">
          <div class="side-card-header">
            <h2 class="side-card-title">弹幕列表</h2>
            <span class="count-pill">{{ allScrollings.length }}</span>
          </div>

          <div v-if="allScrollings.length === 0" class="side-empty">
            暂无弹幕，发一条弹幕活跃气氛吧
          </div>

          <ul v-else class="danmu-list">
            <li
              v-for="(item, idx) in allScrollings"
              :key="item.scrollingId || idx"
              class="danmu-row"
            >
              <span class="danmu-time">{{ formatSeconds(item.videoTime) }}</span>
              <span
                class="danmu-dot"
                :style="{ backgroundColor: item.color || '#315fea' }"
              ></span>
              <span class="danmu-text" :title="item.content">{{ item.content }}</span>
            </li>
          </ul>
        </section>

        <!-- 接下来播放 / 相关推荐 -->
        <section class="panel-card recommend-card">
          <div class="side-card-header">
            <h2 class="side-card-title">相关推荐</h2>
            <button
              type="button"
              class="mini-refresh-btn"
              :disabled="recommendLoading"
              @click="loadRecommendedVideos"
            >
              <Refresh :class="{ spinning: recommendLoading }" />
              <span>换一批</span>
            </button>
          </div>

          <div v-if="recommendLoading" class="recommend-skeleton">
            <el-skeleton :rows="4" animated />
          </div>

          <div v-else-if="recommendedVideos.length === 0" class="side-empty">
            暂无更多推荐视频
          </div>

          <div v-else class="recommend-list">
            <article
              v-for="item in recommendedVideos"
              :key="item.videoId"
              class="recommend-item"
              @click="switchToVideo(item.videoId)"
            >
              <div class="rec-thumb-wrap">
                <img
                  :src="item.coverImg || defaultAvatar"
                  :alt="item.title"
                  class="rec-thumb"
                  loading="lazy"
                  @error="onAvatarError"
                />
              </div>
              <div class="rec-info">
                <h3 class="rec-title" :title="item.title">
                  {{ item.title || '未命名视频' }}
                </h3>
                <span class="rec-date">
                  {{ item.uploaderNickname || '创作者' }}
                  <template v-if="item.category"> · {{ item.category }}</template>
                </span>
              </div>
            </article>
          </div>
        </section>
      </aside>
    </main>

    <!-- 统一的回复评论弹窗（移出 v-for 避免重复实例） -->
    <el-dialog
      v-model="dialogVisible"
      :title="replyTargetName ? `回复 @${replyTargetName}` : '回复评论'"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-input
        v-model.trim="replyComment.content"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        placeholder="请输入回复内容..."
      />
      <template #footer>
        <el-button @click="closeDialog">取消</el-button>
        <el-button type="primary" :loading="submittingReply" @click="confirmInput">
          发送回复
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  ChatDotSquare,
  ChatLineRound,
  Check,
  Clock,
  MagicStick,
  Plus,
  Pointer,
  Refresh,
  Share,
  Star,
  View,
} from "@element-plus/icons-vue";
import videojs from "video.js";
import "video.js/dist/video-js.css";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import Barrage from "@/components/Barrage";
import { followingGetService, setFollowService, unFollowService } from "@/api/follow";
import { addCommentService } from "@/api/comment";
import {
  commentGetByVideoId,
  increaseViewCount,
  scrollingGetByVideoId,
  videoGetByIdService,
  videoRelatedService,
} from "@/api/video";
import {
  getVideoInteractionStatusService,
  recordFollowFromVideoService,
  recordVideoViewService,
  recordWatchProgressService,
  toggleVideoInteractionService,
} from "@/api/analytics";
import { userGetByUserId, userMeService } from "@/api/user";
import { addScrollingService } from "@/api/scrolling";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const playerBoxRef = ref(null);
const vjsHostRef = ref(null);
const videoPlayer = ref(null);
const currentVideoTime = ref(0);
const danmuEnabled = ref(true);
const currentQuality = ref("480p");

let vjsPlayer = null;
let hlsPollTimer = null;
let hlsPollAttempts = 0;

let barrage = null;
const canvasWidth = ref(0);
const canvasHeight = ref(0);

const videoId = ref(null);
const video = ref({ filePath: "" });
const uploader = ref({});
const user = ref({});
const comments = ref([]);
const allScrollings = ref([]);
const pendingScrollings = ref([]);
const recommendedVideos = ref([]);

const pageLoading = ref(true);
const recommendLoading = ref(false);
const followLoading = ref(false);
const sendingDanmu = ref(false);
const submittingComment = ref(false);
const submittingReply = ref(false);
const interactionBusy = ref(false);

const interactionStats = ref({
  liked: false,
  favorited: false,
  likeCount: 0,
  favoriteCount: 0,
  shareCount: 0,
  viewCount: 0,
});
let actualWatchSec = 0;
let lastVideoTimeSample = 0;
let maxProgressPct = 0;
let progressReported = false;

function getOrCreateViewerKey() {
  try {
    let key = localStorage.getItem("vh_viewer_key");
    if (!key) {
      key = `v_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`;
      localStorage.setItem("vh_viewer_key", key);
    }
    return key;
  } catch (e) {
    return "guest";
  }
}

const showColor = ref(false);
const hasHdPermission = computed(() => {
  if (Number(user.value?.roleId) === 4) return true;
  const list = user.value?.permissionList;
  return Array.isArray(list) && list.map(Number).includes(1);
});
const isFollowing = ref(false);
const flag = ref(true);
const followingList = ref([]);

const newComment = ref({
  videoId: 0,
  userId: 0,
  content: "",
});

const newScrolling = ref({
  videoId: 0,
  content: "",
  color: "#FFFFFF",
});

const dialogVisible = ref(false);
const replyTargetName = ref("");
const replyComment = ref({
  videoId: 0,
  userId: 0,
  content: "",
  parentCommentId: 0,
});

const totalCommentCount = computed(() =>
  comments.value.reduce(
    (sum, item) => sum + 1 + (Array.isArray(item.childComment) ? item.childComment.length : 0),
    0
  )
);

function formatCount(val) {
  const n = Number(val);
  return Number.isFinite(n) ? n.toLocaleString("zh-CN") : "0";
}

function handleVideoEnded() {
  if (!videoId.value || progressReported) return;
  progressReported = true;
  maxProgressPct = 100;
  const duration = Math.round(videoPlayer.value?.duration || 0);
  const watched = Math.max(1, Math.round(actualWatchSec) || duration || 1);
  recordWatchProgressService({
    videoId: videoId.value,
    watchSeconds: watched,
    maxProgressPct: 100,
    completed: true,
  }).catch(() => {});
}

function flushWatchProgress(useBeacon = false) {
  if (!videoId.value || progressReported) return;
  const watched = Math.round(actualWatchSec);
  const pct = Math.max(0, Math.min(100, Math.round(maxProgressPct)));
  if (watched < 2 && pct < 5) return;
  progressReported = true;
  const payload = {
    videoId: videoId.value,
    watchSeconds: Math.max(1, watched),
    maxProgressPct: pct,
    completed: pct >= 95,
  };
  if (useBeacon && typeof navigator !== "undefined" && navigator.sendBeacon) {
    try {
      const blob = new Blob([JSON.stringify(payload)], { type: "application/json" });
      navigator.sendBeacon("/api/analytics/video/watch-progress", blob);
      return;
    } catch (e) {
      // fall through to axios
    }
  }
  recordWatchProgressService(payload).catch(() => {});
}

async function handleInteraction(type) {
  if (!videoId.value || interactionBusy.value) return;
  if (type !== "SHARE" && !user.value.userId) {
    ElMessage.warning("请先登录后再操作");
    return;
  }
  interactionBusy.value = true;
  try {
    const res = await toggleVideoInteractionService({
      videoId: videoId.value,
      userId: user.value.userId,
      type,
    });
    if (res?.data) {
      interactionStats.value = {
        ...interactionStats.value,
        ...res.data,
      };
    }
    if (type === "SHARE") {
      try {
        const shareUrl = `${window.location.origin}/Videopage?videoId=${videoId.value}&source=${encodeURIComponent("站外分享")}`;
        await navigator.clipboard.writeText(shareUrl);
        ElMessage.success("分享链接已复制，他人访问将计入站外分享");
      } catch (e) {
        ElMessage.success("已记录分享");
      }
    } else if (type === "LIKE") {
      ElMessage.success(interactionStats.value.liked ? "点赞成功" : "已取消点赞");
    } else if (type === "FAVORITE") {
      ElMessage.success(interactionStats.value.favorited ? "收藏成功" : "已取消收藏");
    }
  } finally {
    interactionBusy.value = false;
  }
}

function formatDate(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime);
  return str.length >= 10 ? str.substring(0, 10) : str;
}

function formatDateTime(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime).replace("T", " ");
  return str.length >= 16 ? str.substring(0, 16) : str;
}

function formatSeconds(sec) {
  const num = Number(sec);
  if (Number.isNaN(num) || num < 0) return "00:00";
  const mins = Math.floor(num / 60);
  const rem = Math.floor(num % 60);
  return `${String(mins).padStart(2, "0")}:${String(rem).padStart(2, "0")}`;
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function initBarrage() {
  const canvasEl = document.getElementById("myCanvas");
  if (!canvasEl) return;
  const w = canvasEl.offsetWidth || playerBoxRef.value?.offsetWidth || 640;
  const h = canvasEl.offsetHeight || Math.round(w * 0.42);
  if (w <= 0 || h <= 0) return;
  canvasWidth.value = w;
  canvasHeight.value = h;
  barrage = new Barrage.Barrage("myCanvas", w, h, 5, 24);
}

function rebuildPendingScrollings(fromTime = 0) {
  pendingScrollings.value = [...allScrollings.value]
    .filter((s) => Number(s.videoTime) >= fromTime)
    .sort((a, b) => Number(a.videoTime) - Number(b.videoTime));
}

function updateCurrentTime() {
  if (!videoPlayer.value) return;
  const now = videoPlayer.value.currentTime || 0;
  currentVideoTime.value = now;
  if (!videoPlayer.value.paused) {
    const delta = now - lastVideoTimeSample;
    if (delta > 0 && delta <= 2.5) {
      actualWatchSec += delta;
    }
  }
  lastVideoTimeSample = now;
  const duration = videoPlayer.value.duration;
  if (duration && Number.isFinite(duration) && duration > 0) {
    const pct = Math.min(100, (now / duration) * 100);
    if (pct > maxProgressPct) {
      maxProgressPct = pct;
    }
  }
}

function handleVideoSeeked() {
  if (!videoPlayer.value) return;
  lastVideoTimeSample = videoPlayer.value.currentTime || 0;
  rebuildPendingScrollings(videoPlayer.value.currentTime);
}

watch(currentVideoTime, (newTime) => {
  if (!danmuEnabled.value || !barrage) return;
  while (
    pendingScrollings.value.length > 0 &&
    newTime >= Number(pendingScrollings.value[0].videoTime)
  ) {
    const item = pendingScrollings.value.shift();
    if (item?.content) {
      barrage.addTest(item.content, item.color || "#FFFFFF");
    }
  }
});

async function setFollow() {
  if (!user.value.userId || !uploader.value.userId || followLoading.value) return;
  followLoading.value = true;
  try {
    await setFollowService(user.value.userId, uploader.value.userId);
    isFollowing.value = true;
    if (videoId.value) {
      recordFollowFromVideoService(videoId.value).catch(() => {});
    }
    ElMessage.success("关注成功");
  } catch (e) {
    ElMessage.error("关注失败，请稍后重试");
  } finally {
    followLoading.value = false;
  }
}

async function unFollow() {
  if (!user.value.userId || !uploader.value.userId || followLoading.value) return;
  followLoading.value = true;
  try {
    await unFollowService(user.value.userId, uploader.value.userId);
    isFollowing.value = false;
    ElMessage.success("已取消关注");
  } catch (e) {
    ElMessage.error("取消关注失败，请稍后重试");
  } finally {
    followLoading.value = false;
  }
}

async function refreshComments() {
  const res = await commentGetByVideoId(videoId.value);
  comments.value = Array.isArray(res?.data) ? res.data : [];
}

async function addComment() {
  const content = newComment.value.content.trim();
  if (!content) {
    ElMessage.warning("请先输入评论内容");
    return;
  }
  submittingComment.value = true;
  try {
    const payload = {
      videoId: videoId.value,
      userId: user.value.userId,
      content,
    };
    const result = await addCommentService(payload);
    newComment.value.content = "";
    if (result.code === 0) {
      ElMessage.success(result.data || "评论发布成功");
    } else if (result.code === 1) {
      ElMessage.error(result.message || "评论未能通过审核");
    }
    await refreshComments();
  } finally {
    submittingComment.value = false;
  }
}

function replyToComment(comment) {
  replyTargetName.value = comment.user?.nickname || "该用户";
  replyComment.value = {
    parentCommentId: comment.commentId,
    videoId: videoId.value,
    userId: user.value.userId,
    content: "",
  };
  dialogVisible.value = true;
}

function closeDialog() {
  dialogVisible.value = false;
  replyComment.value.content = "";
}

async function confirmInput() {
  const content = replyComment.value.content.trim();
  if (!content) {
    ElMessage.warning("请输入回复内容");
    return;
  }
  submittingReply.value = true;
  try {
    const result = await addCommentService({
      ...replyComment.value,
      content,
    });
    if (result.code === 0) {
      ElMessage.success(result.data || "回复成功");
    } else if (result.code === 1) {
      ElMessage.error(result.message || "回复未能通过审核");
    }
    closeDialog();
    await refreshComments();
  } finally {
    submittingReply.value = false;
  }
}

async function addScrolling() {
  const content = newScrolling.value.content.trim();
  if (!content) {
    ElMessage.warning("请输入弹幕内容");
    return;
  }
  const videoElement = videoPlayer.value;
  const currentTime = videoElement ? videoElement.currentTime : 0;
  if (videoElement && !videoElement.paused) {
    videoElement.pause();
  }

  sendingDanmu.value = true;
  try {
    const color = newScrolling.value.color || "#FFFFFF";
    const payload = {
      videoId: videoId.value,
      content,
      color,
      videoTime: currentTime,
    };
    const result = await addScrollingService(payload);
    newScrolling.value.content = "";

    if (result.code === 0) {
      ElMessage.success(result.data || "弹幕发送成功");
      allScrollings.value.push({
        content,
        color,
        videoTime: currentTime,
      });
      allScrollings.value.sort((a, b) => Number(a.videoTime) - Number(b.videoTime));
      if (danmuEnabled.value && barrage) {
        barrage.addTest(content, color);
      }
    } else if (result.code === 1) {
      ElMessage.error(result.message || "弹幕未能通过审核");
    }
  } finally {
    sendingDanmu.value = false;
  }
}

async function loadRecommendedVideos() {
  if (!videoId.value) return;
  recommendLoading.value = true;
  try {
    const res = await videoRelatedService(videoId.value, 6);
    const list = Array.isArray(res?.data) ? res.data : [];
    recommendedVideos.value = list.filter((v) => v.videoId !== videoId.value).slice(0, 6);
  } catch (e) {
    recommendedVideos.value = [];
  } finally {
    recommendLoading.value = false;
  }
}

async function switchToVideo(targetVideoId) {
  if (!targetVideoId || targetVideoId === videoId.value) return;
  flushWatchProgress(false);
  await router.push({
    path: "/Videopage",
    query: { videoId: targetVideoId, source: "相关推荐" },
  });
}

function goHome() {
  router.push("/home");
}

function goCreateHome() {
  router.push("/CreatHome");
}

function goProfile() {
  router.push("/PersonalInformation");
}

function stopHlsPolling() {
  if (hlsPollTimer) {
    clearInterval(hlsPollTimer);
    hlsPollTimer = null;
  }
  hlsPollAttempts = 0;
}

function disposeVideoJsPlayer() {
  stopHlsPolling();
  if (vjsPlayer) {
    try {
      vjsPlayer.dispose();
    } catch {
      // ignore dispose errors
    }
    vjsPlayer = null;
  }
  videoPlayer.value = null;
  if (vjsHostRef.value) {
    vjsHostRef.value.innerHTML = "";
  }
}

function ensureVideoJsInstance() {
  if (vjsPlayer) return vjsPlayer;
  if (!vjsHostRef.value) return null;

  vjsHostRef.value.innerHTML = "";
  const el = document.createElement("video");
  el.className = "video-js vjs-big-play-centered vjs-fill video-element";
  el.setAttribute("playsinline", "playsinline");
  vjsHostRef.value.appendChild(el);

  vjsPlayer = videojs(el, {
    controls: true,
    preload: "metadata",
    fill: true,
    playbackRates: [0.75, 1, 1.25, 1.5, 2],
    html5: {
      vhs: {
        overrideNative: true,
        withCredentials: true,
      },
      nativeAudioTracks: false,
      nativeVideoTracks: false,
    },
  });

  videoPlayer.value = vjsHostRef.value.querySelector("video") || el;
  vjsPlayer.on("timeupdate", () => {
    videoPlayer.value = vjsHostRef.value?.querySelector("video") || videoPlayer.value;
    updateCurrentTime();
  });
  vjsPlayer.on("seeked", () => {
    videoPlayer.value = vjsHostRef.value?.querySelector("video") || videoPlayer.value;
    handleVideoSeeked();
  });
  vjsPlayer.on("ended", () => {
    handleVideoEnded();
  });
  return vjsPlayer;
}

function resolveHlsStreamUrl(quality) {
  const vid = video.value?.videoId;
  if (quality === "1080p") {
    return video.value?.hls1080pPath || `/media/hls/${vid}/1080p/index.m3u8`;
  }
  return video.value?.hls480pPath || `/media/hls/${vid}/480p/index.m3u8`;
}

function loadPlayerSource(desiredQuality, preserveState = false) {
  const player = ensureVideoJsInstance();
  if (!player) return;

  const wasPaused = preserveState ? player.paused() : true;
  const resumeTime = preserveState ? Number(player.currentTime() || 0) : 0;
  const currentRate = preserveState ? Number(player.playbackRate() || 1) : 1;

  if (video.value?.hlsStatus === "READY" && video.value?.videoId) {
    const effective =
      desiredQuality === "1080p" && hasHdPermission.value ? "1080p" : "480p";
    currentQuality.value = effective;
    const hlsUrl = resolveHlsStreamUrl(effective);
    player.src({
      src: hlsUrl,
      type: "application/x-mpegURL",
    });
  } else if (video.value?.filePath) {
    currentQuality.value = hasHdPermission.value ? "1080p" : "480p";
    player.src({
      src: video.value.filePath,
      type: "video/mp4",
    });
  } else {
    return;
  }

  if (preserveState && (resumeTime > 0 || !wasPaused)) {
    player.one("loadedmetadata", () => {
      if (resumeTime > 0) {
        player.currentTime(resumeTime);
      }
      if (currentRate && currentRate !== 1) {
        player.playbackRate(currentRate);
      }
      if (!wasPaused) {
        player.play().catch(() => {});
      }
    });
  }
}

function selectQuality(targetQuality) {
  if (targetQuality === "1080p" && !hasHdPermission.value) {
    ElMessage.warning(
      "当前账号未开启「高清视频观看权限」，仅支持 480P 标清播放，请联系管理员开通"
    );
    if (currentQuality.value !== "480p" && video.value?.hlsStatus === "READY") {
      loadPlayerSource("480p", true);
    }
    return;
  }
  if (video.value?.hlsStatus !== "READY") {
    ElMessage.info("多码率 HLS 切片正在生成中，完成后即可无缝切换 480P / 1080P 画质");
    return;
  }
  if (currentQuality.value === targetQuality) return;
  loadPlayerSource(targetQuality, true);
  ElMessage.success(
    targetQuality === "1080p" ? "已切换至 1080P 高清 HLS 流" : "已切换至 480P 标清 HLS 流"
  );
}

function startHlsPollingIfNeeded(targetVid) {
  stopHlsPolling();
  if (
    !targetVid ||
    video.value?.hlsStatus === "READY" ||
    video.value?.hlsStatus === "FAILED"
  ) {
    return;
  }
  hlsPollTimer = setInterval(async () => {
    hlsPollAttempts += 1;
    if (hlsPollAttempts > 45 || videoId.value !== targetVid) {
      stopHlsPolling();
      return;
    }
    try {
      const res = await videoGetByIdService(targetVid, { showErrorAlert: false });
      const latest = res?.data;
      if (!latest || videoId.value !== targetVid) return;
      video.value = { ...video.value, ...latest };
      if (latest.hlsStatus === "READY") {
        stopHlsPolling();
        loadPlayerSource(hasHdPermission.value ? "1080p" : "480p", true);
      } else if (latest.hlsStatus === "FAILED") {
        stopHlsPolling();
      }
    } catch {
      // ignore background poll errors
    }
  }, 3500);
}

async function syncCurrentUserPermissions() {
  if (!userInfoStore.info?.userId) return;
  try {
    const meRes = await userMeService();
    if (meRes?.code === 0 && meRes.data) {
      user.value = meRes.data;
      userInfoStore.setInfo(meRes.data);
    }
  } catch {
    // ignore guest or expired state
  }
}

async function loadPageData(id) {
  stopHlsPolling();
  pageLoading.value = true;
  videoId.value = Number(id);
  currentVideoTime.value = 0;

  try {
    user.value = userInfoStore.info || {};
    const [videoRes, commentsRes, scrollingsRes] = await Promise.all([
      videoGetByIdService(videoId.value, { showErrorAlert: false }),
      commentGetByVideoId(videoId.value),
      scrollingGetByVideoId(videoId.value),
      syncCurrentUserPermissions(),
    ]);

    if (videoRes?.code !== 0 || !videoRes?.data) {
      ElMessage.warning(videoRes?.message || "该视频不存在或已下架");
      video.value = { title: videoRes?.message || "视频不可用", filePath: "" };
      comments.value = [];
      allScrollings.value = [];
      return;
    }

    video.value = videoRes.data;
    comments.value = Array.isArray(commentsRes?.data) ? commentsRes.data : [];
    allScrollings.value = (Array.isArray(scrollingsRes?.data) ? scrollingsRes.data : []).sort(
      (a, b) => Number(a.videoTime) - Number(b.videoTime)
    );
    rebuildPendingScrollings(0);

    const perms = Array.isArray(user.value?.permissionList)
      ? user.value.permissionList.map(Number)
      : [];
    showColor.value = Number(user.value?.roleId) === 4 || perms.includes(3);

    const sideTasks = [];
    if (video.value.uploaderId != null) {
      sideTasks.push(
        userGetByUserId(video.value.uploaderId).then((res) => {
          uploader.value = res?.data || {};
        })
      );
    }
    if (user.value.userId != null) {
      sideTasks.push(
        followingGetService(user.value.userId).then((res) => {
          followingList.value = Array.isArray(res?.data) ? res.data : [];
        })
      );
    }
    const rawSource = typeof route.query.source === "string" ? route.query.source : "直接访问";
    sideTasks.push(
      recordVideoViewService({
        videoId: videoId.value,
        userId: user.value.userId || null,
        viewerKey: getOrCreateViewerKey(),
        trafficSource: rawSource,
      })
        .then(() =>
          getVideoInteractionStatusService(videoId.value, user.value.userId || undefined)
        )
        .then((res) => {
          if (res?.data) {
            interactionStats.value = {
              ...interactionStats.value,
              ...res.data,
            };
          }
        })
    );
    actualWatchSec = 0;
    lastVideoTimeSample = 0;
    maxProgressPct = 0;
    progressReported = false;
    await Promise.allSettled(sideTasks);

    isFollowing.value = followingList.value.includes(uploader.value.userId);
    flag.value = user.value.userId !== uploader.value.userId;
  } finally {
    pageLoading.value = false;
    await nextTick();
    loadPlayerSource(hasHdPermission.value ? "1080p" : "480p", false);
    startHlsPollingIfNeeded(videoId.value);
    initBarrage();
    loadRecommendedVideos();
  }
}

let resizeTimer = null;
function handleResize() {
  clearTimeout(resizeTimer);
  resizeTimer = setTimeout(() => {
    initBarrage();
  }, 200);
}

watch(
  () => route.query.videoId,
  (newId) => {
    if (newId) {
      loadPageData(newId);
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }
);

function handlePageHide() {
  flushWatchProgress(true);
}

onMounted(() => {
  if (route.query.videoId) {
    loadPageData(route.query.videoId);
  } else {
    pageLoading.value = false;
  }
  window.addEventListener("resize", handleResize);
  window.addEventListener("pagehide", handlePageHide);
});

onBeforeUnmount(() => {
  flushWatchProgress(false);
  disposeVideoJsPlayer();
  window.removeEventListener("resize", handleResize);
  window.removeEventListener("pagehide", handlePageHide);
  clearTimeout(resizeTimer);
});
</script>

<style scoped>
.interaction-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 18px;
  background: #fff;
  border-top: 1px solid #eef2f8;
  flex-wrap: wrap;
}

.interact-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  color: #3f4f6b;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.interact-btn svg {
  width: 15px;
  height: 15px;
}

.interact-btn:hover {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #eef3ff;
}

.interact-btn.active {
  border-color: #f43f5e;
  background: #fff1f2;
  color: #e11d48;
}

.interact-btn.star.active {
  border-color: #f59e0b;
  background: #fffbeb;
  color: #d97706;
}

.interact-count {
  font-variant-numeric: tabular-nums;
  opacity: 0.85;
}

.watch-page,
.watch-page * {
  box-sizing: border-box;
}

.watch-page {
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
  max-width: 1360px;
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
  gap: 10px;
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

.user-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 12px 3px 3px;
  border: 1px solid #dce3ef;
  border-radius: 999px;
  background: #fff;
  cursor: pointer;
}

.nav-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e5ebf5;
}

.nav-nickname {
  font-size: 13px;
  font-weight: 600;
  color: #17223a;
  max-width: 90px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 主观影双栏布局 */
.watch-layout {
  max-width: 1360px;
  margin: 0 auto;
  padding: 22px 24px 56px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 24px;
  align-items: start;
}

.primary-column {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}

.side-column {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}

/* 视频标题区 */
.video-header {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.video-title {
  margin: 0;
  font-size: 22px;
  font-weight: 750;
  line-height: 1.35;
  color: #17223a;
}

.video-meta-bar {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  color: #6b7a99;
}

.meta-item svg {
  width: 14px;
  height: 14px;
}

/* 播放器卡片 */
.player-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 10px 28px rgba(15, 27, 51, 0.08);
}

.video-stage {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #0b101b;
  overflow: hidden;
}

.vjs-host {
  width: 100%;
  height: 100%;
}

.vjs-host :deep(.video-js) {
  width: 100%;
  height: 100%;
  background: #000;
  font-family: inherit;
}

.video-element {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: contain;
  background: #000;
}

/* 弹幕画布仅覆盖上方 75%，且 pointer-events: none 不遮挡播放控件 */
.danmu-canvas {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 75%;
  pointer-events: none;
  z-index: 4;
}

/* 舞台右上角 HLS 多码率画质切换条 */
.stage-quality-pill {
  position: absolute;
  top: 12px;
  right: 12px;
  z-index: 6;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 6px;
  border-radius: 999px;
  background: rgba(11, 16, 27, 0.72);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.16);
  opacity: 0.88;
  transition: opacity 0.2s ease;
}

.video-stage:hover .stage-quality-pill {
  opacity: 1;
}

.hls-status-tag {
  font-size: 10.5px;
  font-weight: 750;
  padding: 2px 7px;
  border-radius: 999px;
  letter-spacing: 0.03em;
}

.hls-status-tag.ready {
  background: rgba(16, 185, 129, 0.22);
  color: #6ee7b7;
  border: 1px solid rgba(52, 211, 153, 0.35);
}

.hls-status-tag.processing {
  background: rgba(245, 158, 11, 0.22);
  color: #fcd34d;
  border: 1px solid rgba(251, 191, 36, 0.35);
}

.quality-opt-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  border-radius: 999px;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 650;
  color: rgba(241, 245, 255, 0.82);
  background: transparent;
  cursor: pointer;
  transition: all 0.16s ease;
}

.quality-opt-btn:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.12);
}

.quality-opt-btn.active {
  background: #315fea;
  color: #fff;
}

.quality-opt-btn.locked {
  opacity: 0.78;
}

.q-badge {
  font-size: 10px;
  font-weight: 750;
  padding: 1px 5px;
  border-radius: 4px;
  line-height: 1.2;
}

.q-badge.hd {
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
}

.q-badge.lock {
  background: rgba(245, 158, 11, 0.25);
  color: #fde68a;
}

.bar-quality-group {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.bar-quality-label {
  font-size: 12.5px;
  font-weight: 600;
  color: #6b7a99;
}

.bar-quality-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 5px 11px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  color: #4c5a73;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.16s ease;
}

.bar-quality-btn:hover {
  border-color: #b8c9f9;
  color: #254ecb;
}

.bar-quality-btn.active {
  border-color: #315fea;
  background: #315fea;
  color: #fff;
}

.bar-quality-btn.locked {
  color: #8b98b2;
}

/* 一体化弹幕发送栏 */
.danmu-bar {
  padding: 12px 16px;
  background: #fff;
  border-top: 1px solid #edf1f7;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.danmu-status {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.danmu-count-text {
  font-size: 13px;
  color: #5b6b88;
  font-weight: 500;
}

.danmu-toggle {
  border: 1px solid #dce3ef;
  background: #f1f4fa;
  color: #64748b;
  font-size: 12px;
  font-weight: 650;
  padding: 5px 11px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.danmu-toggle.active {
  background: #eef3ff;
  border-color: #bfd1fb;
  color: #254ecb;
}

.danmu-form {
  flex: 1;
  min-width: 240px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.color-picker-wrap {
  display: flex;
  align-items: center;
}

.danmu-input {
  flex: 1;
  min-width: 0;
  height: 36px;
  padding: 0 14px;
  border: 1px solid #dce3ef;
  border-radius: 999px;
  background: #f5f7fb;
  font-size: 13.5px;
  color: #17223a;
  outline: none;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.danmu-input:focus {
  background: #fff;
  border-color: #315fea;
}

.danmu-submit-btn {
  height: 36px;
  padding: 0 16px;
  border: none;
  border-radius: 999px;
  background: #315fea;
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  flex-shrink: 0;
  transition: background-color 0.18s ease;
}

.danmu-submit-btn:hover:not(:disabled) {
  background: #254ecb;
}

.danmu-submit-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

/* 通用面板卡 */
.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 20px;
  box-shadow: 0 4px 16px rgba(23, 34, 58, 0.04);
}

.desc-card {
  padding: 16px 20px;
}

.panel-subtitle {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: #4c5a73;
}

.video-desc-text {
  margin: 0;
  font-size: 14px;
  line-height: 1.65;
  color: #334155;
  white-space: pre-wrap;
}

/* 评论区 */
.comments-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 18px;
}

.panel-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #17223a;
}

.count-pill {
  font-size: 12px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  background: #eef3ff;
  color: #254ecb;
}

.comment-composer {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 20px;
  border-bottom: 1px solid #eef2f8;
  margin-bottom: 20px;
}

.composer-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.composer-body {
  flex: 1;
  min-width: 0;
}

.composer-textarea {
  width: 100%;
  padding: 10px 14px;
  border-radius: 12px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  font: inherit;
  font-size: 14px;
  color: #17223a;
  resize: vertical;
  outline: none;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.composer-textarea:focus {
  background: #fff;
  border-color: #315fea;
}

.composer-footer {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.composer-tip {
  font-size: 12px;
  color: #8b98b2;
}

.primary-btn {
  padding: 8px 18px;
  border: none;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.18s ease;
}

.primary-btn:hover:not(:disabled) {
  background: #254ecb;
}

.primary-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.comment-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.comment-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f3f9;
}

.comment-item:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.comment-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.comment-main {
  flex: 1;
  min-width: 0;
}

.comment-top {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.comment-author {
  font-size: 14px;
  font-weight: 650;
  color: #17223a;
}

.comment-item.is-pinned {
  background: #f8faff;
  padding: 14px;
  border-radius: 12px;
  border: 1px solid #dbe6fd;
}

.pin-tag {
  font-size: 11px;
  font-weight: 750;
  color: #b45309;
  background: #fef3c7;
  border: 1px solid #fde68a;
  padding: 1px 7px;
  border-radius: 4px;
}

.up-tag {
  font-size: 11px;
  font-weight: 700;
  color: #254ecb;
  background: #eef3ff;
  border: 1px solid #d5e0fa;
  padding: 1px 6px;
  border-radius: 4px;
}

.comment-time {
  font-size: 12px;
  color: #8b98b2;
}

.comment-body-text {
  margin: 6px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: #2c3a54;
  word-break: break-word;
}

.comment-actions {
  margin-top: 8px;
}

.reply-trigger {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  background: transparent;
  color: #6b7a99;
  font-size: 12.5px;
  font-weight: 600;
  padding: 3px 6px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.reply-trigger svg {
  width: 14px;
  height: 14px;
}

.reply-trigger:hover {
  color: #254ecb;
  background: #eef3ff;
}

/* 嵌套回复 */
.reply-list {
  list-style: none;
  margin: 12px 0 0;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f6f8fc;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.reply-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.reply-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.reply-main {
  flex: 1;
  min-width: 0;
}

/* 右侧：创作者卡片 */
.uploader-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.uploader-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.uploader-avatar {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  object-fit: cover;
  border: 2px solid #eef3ff;
  flex-shrink: 0;
}

.uploader-meta {
  min-width: 0;
}

.uploader-name {
  font-size: 16px;
  font-weight: 700;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.uploader-sub {
  margin-top: 2px;
  font-size: 12.5px;
  color: #7c8aa5;
}

.follow-btn {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 9px 14px;
  border-radius: 10px;
  font-size: 13.5px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.18s ease;
}

.follow-btn svg {
  width: 15px;
  height: 15px;
}

.follow-btn.primary {
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
}

.follow-btn.primary:hover:not(:disabled) {
  background: #254ecb;
}

.follow-btn.following {
  border: 1px solid #dce3ef;
  background: #f5f7fb;
  color: #4c5a73;
}

.follow-btn.following:hover:not(:disabled) {
  border-color: #f3c4ca;
  background: #fff3f4;
  color: #c93b4b;
}

.self-badge {
  display: block;
  text-align: center;
  padding: 8px 12px;
  border-radius: 10px;
  background: #f4f7fc;
  color: #64748b;
  font-size: 13px;
  font-weight: 600;
}

/* 右侧：弹幕列表 */
.side-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.side-card-title {
  margin: 0;
  font-size: 15.5px;
  font-weight: 700;
  color: #17223a;
}

.side-empty {
  font-size: 13px;
  color: #8b98b2;
  text-align: center;
  padding: 18px 8px;
}

.danmu-list {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 220px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.danmu-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  padding: 5px 8px;
  border-radius: 8px;
  background: #f8faff;
}

.danmu-time {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  color: #7c8aa5;
  flex-shrink: 0;
}

.danmu-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  border: 1px solid rgba(23, 34, 58, 0.15);
  flex-shrink: 0;
}

.danmu-text {
  color: #2c3a54;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 右侧：相关推荐 */
.mini-refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  background: transparent;
  color: #315fea;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  padding: 3px 6px;
  border-radius: 6px;
}

.mini-refresh-btn svg {
  width: 13px;
  height: 13px;
}

.mini-refresh-btn:hover:not(:disabled) {
  background: #eef3ff;
}

.spinning {
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

.recommend-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.recommend-item {
  display: grid;
  grid-template-columns: 124px minmax(0, 1fr);
  gap: 10px;
  cursor: pointer;
  padding: 6px;
  margin: -6px;
  border-radius: 10px;
  transition: background-color 0.18s ease;
}

.recommend-item:hover {
  background: #f4f7ff;
}

.rec-thumb-wrap {
  width: 124px;
  aspect-ratio: 16 / 9;
  border-radius: 8px;
  overflow: hidden;
  background: #17223a;
}

.rec-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.rec-info {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-width: 0;
}

.rec-title {
  margin: 0;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.38;
  color: #17223a;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.recommend-item:hover .rec-title {
  color: #254ecb;
}

.rec-date {
  font-size: 12px;
  color: #8b98b2;
}

/* 响应式 */
@media (max-width: 1040px) {
  .watch-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .nav-inner {
    padding: 10px 16px;
  }

  .watch-layout {
    padding: 16px 16px 40px;
  }

  .video-title {
    font-size: 19px;
  }

  .nav-nickname {
    display: none;
  }
}
</style>
