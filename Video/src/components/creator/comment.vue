<template>
  <div class="studio-page">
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
          <span class="nav-page-title">评论管理</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goMyVideos">
            <ArrowLeft />
            <span>返回作品列表</span>
          </button>
          <button type="button" class="nav-btn" @click="goCreatHome">
            创作中心
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 作品上下文卡片 -->
      <section class="panel-card video-context-card">
        <div class="context-left">
          <img
            :src="video.coverImg || defaultAvatar"
            :alt="video.title || '视频封面'"
            class="context-thumb"
            @error="onAvatarError"
          />
          <div class="context-info">
            <span class="context-badge">作品互动评论管理</span>
            <h1 class="context-title">{{ video.title || `视频 #${videoId || '--'}` }}</h1>
            <p class="context-sub">
              共 {{ totalCommentCount }} 条评论与回复 · 支持回复、置顶精选评论与清理违规评论
            </p>
          </div>
        </div>

        <div class="context-actions">
          <button type="button" class="nav-btn" @click="previewVideo">
            <VideoPlay />
            <span>播放视频</span>
          </button>
          <button type="button" class="nav-btn primary-soft" @click="goData">
            <DataAnalysis />
            <span>查看数据</span>
          </button>
        </div>
      </section>

      <!-- 评论列表卡片 -->
      <section class="panel-card">
        <div class="section-head">
          <h2>观众评论</h2>
          <span class="count-pill">{{ comments.length }} 条主评论</span>
        </div>

        <div v-if="loading" class="skeleton-wrap">
          <el-skeleton :rows="5" animated />
        </div>

        <div v-else-if="comments.length === 0" class="empty-wrap">
          <el-empty description="该视频暂时还没有观众评论" />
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
                <span v-if="comment.isPinned" class="pin-badge">UP主置顶</span>
                <span class="comment-author">
                  {{ comment.user?.nickname || '匿名用户' }}
                </span>
                <span v-if="comment.userId === video.uploaderId" class="up-tag">UP主</span>
                <span class="comment-time">{{ formatDateTime(comment.createTime) }}</span>
              </div>

              <p class="comment-body-text">{{ comment.content }}</p>

              <div class="comment-actions">
                <button
                  type="button"
                  class="action-btn reply"
                  @click="replyToComment(comment)"
                >
                  <ChatLineRound />
                  <span>回复评论</span>
                </button>

                <button
                  type="button"
                  :class="['action-btn pin', { active: comment.isPinned }]"
                  :disabled="busyCommentId === comment.commentId"
                  @click="togglePinComment(comment)"
                >
                  <Top />
                  <span>{{ comment.isPinned ? '取消置顶' : '置顶评论' }}</span>
                </button>

                <button
                  type="button"
                  class="action-btn delete"
                  :disabled="busyCommentId === comment.commentId"
                  @click="handleDeleteComment(comment, false)"
                >
                  <Delete />
                  <span>删除评论</span>
                </button>
              </div>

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
                    <div class="reply-head-row">
                      <div class="comment-top">
                        <span class="comment-author">
                          {{ reply.user?.nickname || '匿名用户' }}
                        </span>
                        <span v-if="reply.userId === video.uploaderId" class="up-tag">UP主</span>
                        <span class="comment-time">{{ formatDateTime(reply.createTime) }}</span>
                      </div>

                      <button
                        type="button"
                        class="mini-delete-btn"
                        :disabled="busyCommentId === reply.commentId"
                        title="删除该条回复"
                        @click="handleDeleteComment(reply, true)"
                      >
                        <Delete />
                        <span>删除</span>
                      </button>
                    </div>
                    <p class="comment-body-text">{{ reply.content }}</p>
                  </div>
                </li>
              </ul>
            </div>
          </li>
        </ul>
      </section>
    </main>

    <!-- 统一回复弹窗 -->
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
        placeholder="输入你的回复内容..."
      />
      <template #footer>
        <el-button @click="closeDialog">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmInput">
          发送回复
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  ChatLineRound,
  DataAnalysis,
  Delete,
  Top,
  VideoPlay,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { commentGetByVideoId, videoGetByIdService } from "@/api/video";
import {
  addCommentService,
  deleteCommentService,
  pinCommentService,
} from "@/api/comment";
import { useUserInfoStore } from "@/stores/userInfo";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const comments = ref([]);
const video = ref({});
const videoId = ref(null);
const user = ref({});
const loading = ref(true);
const busyCommentId = ref(null);

const dialogVisible = ref(false);
const replyTargetName = ref("");
const submitting = ref(false);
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

function formatDateTime(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime).replace("T", " ");
  return str.length >= 16 ? str.substring(0, 16) : str;
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

async function reloadComments() {
  const refreshed = await commentGetByVideoId(videoId.value);
  comments.value = Array.isArray(refreshed?.data) ? refreshed.data : [];
}

function replyToComment(comment) {
  replyTargetName.value = comment.user?.nickname || "观众";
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
  submitting.value = true;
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
    await reloadComments();
  } finally {
    submitting.value = false;
  }
}

async function togglePinComment(comment) {
  const nextPinned = !comment.isPinned;
  busyCommentId.value = comment.commentId;
  try {
    const res = await pinCommentService(comment.commentId, nextPinned);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "操作失败");
      return;
    }
    ElMessage.success(nextPinned ? "已将该评论设为置顶" : "已取消置顶该评论");
    await reloadComments();
  } finally {
    busyCommentId.value = null;
  }
}

async function handleDeleteComment(target, isReply = false) {
  const hasChildren = !isReply && Array.isArray(target.childComment) && target.childComment.length > 0;
  const confirmMsg = hasChildren
    ? `确定删除「${target.user?.nickname || "该用户"}」的评论及其下属 ${target.childComment.length} 条回复吗？`
    : `确定删除「${target.user?.nickname || "该用户"}」的这条${isReply ? "回复" : "评论"}吗？`;

  try {
    await ElMessageBox.confirm(confirmMsg, "删除评论确认", {
      confirmButtonText: "确认删除",
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }

  busyCommentId.value = target.commentId;
  try {
    const res = await deleteCommentService(target.commentId);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "删除评论失败");
      return;
    }
    ElMessage.success("评论已删除");
    await reloadComments();
  } finally {
    busyCommentId.value = null;
  }
}

function goHome() {
  router.push("/home");
}

function goCreatHome() {
  router.push("/CreatHome");
}

function goMyVideos() {
  router.push({ path: "/myVideo", query: { flag: 1 } });
}

function goData() {
  router.push({ path: "/data", query: { videoId: videoId.value } });
}

function previewVideo() {
  if (!videoId.value) return;
  window.open(`/Videopage?videoId=${videoId.value}`, "_blank");
}

onMounted(async () => {
  user.value = userInfoStore.info || {};
  videoId.value = Number(route.query.videoId);

  try {
    const [commentRes, videoRes] = await Promise.allSettled([
      commentGetByVideoId(videoId.value),
      videoGetByIdService(videoId.value),
    ]);
    if (commentRes.status === "fulfilled" && Array.isArray(commentRes.value?.data)) {
      comments.value = commentRes.value.data;
    }
    if (videoRes.status === "fulfilled" && videoRes.value?.data) {
      video.value = videoRes.value.data;
    }
  } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
.studio-page,
.studio-page * {
  box-sizing: border-box;
}

.studio-page {
  min-height: 100vh;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

.top-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #e3e9f4;
}

.nav-inner {
  max-width: 1020px;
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
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
}

.brand-mark svg {
  width: 20px;
  height: 20px;
}

.brand-name {
  font-size: 19px;
  font-weight: 750;
  letter-spacing: -0.03em;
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

.main-content {
  max-width: 1020px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 22px 24px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
}

.video-context-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.context-left {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
  flex: 1;
}

.context-thumb {
  width: 132px;
  aspect-ratio: 16 / 9;
  border-radius: 10px;
  object-fit: cover;
  background: #17223a;
  flex-shrink: 0;
}

.context-info {
  min-width: 0;
}

.context-badge {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 650;
  color: #254ecb;
  background: #eef3ff;
  padding: 3px 9px;
  border-radius: 999px;
}

.context-title {
  margin: 6px 0 4px;
  font-size: 19px;
  font-weight: 750;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.context-sub {
  margin: 0;
  font-size: 13px;
  color: #7c8aa5;
}

.context-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.section-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 20px;
}

.section-head h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
}

.count-pill {
  font-size: 12px;
  font-weight: 650;
  color: #254ecb;
  background: #eef3ff;
  padding: 3px 10px;
  border-radius: 999px;
}

.empty-wrap {
  padding: 28px 0;
}

.comment-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.comment-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f0f3f9;
}

.comment-item.is-pinned {
  padding: 16px;
  border-radius: 12px;
  border: 1px solid #dbe6fd;
  background: #f8faff;
}

.comment-item:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.comment-item.is-pinned:last-child {
  padding-bottom: 16px;
  border-bottom: 1px solid #dbe6fd;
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

.pin-badge {
  font-size: 11px;
  font-weight: 750;
  color: #b45309;
  background: #fef3c7;
  border: 1px solid #fde68a;
  padding: 1px 7px;
  border-radius: 4px;
}

.comment-author {
  font-size: 14px;
  font-weight: 650;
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
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.action-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 8px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  color: #3f4f6b;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.16s ease;
}

.action-btn svg {
  width: 13.5px;
  height: 13.5px;
}

.action-btn.reply {
  color: #254ecb;
}

.action-btn.reply:hover {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.action-btn.pin:hover:not(:disabled) {
  border-color: #fcd34d;
  background: #fffbeb;
  color: #b45309;
}

.action-btn.pin.active {
  border-color: #fde68a;
  background: #fef3c7;
  color: #b45309;
}

.action-btn.delete:hover:not(:disabled) {
  border-color: #fecdd3;
  background: #fff1f2;
  color: #e11d48;
}

.action-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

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

.comment-item.is-pinned .reply-list {
  background: #eef3fc;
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

.reply-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.mini-delete-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: none;
  background: transparent;
  color: #8b98b2;
  font-size: 12px;
  font-weight: 600;
  padding: 2px 6px;
  border-radius: 6px;
  cursor: pointer;
}

.mini-delete-btn svg {
  width: 12.5px;
  height: 12.5px;
}

.mini-delete-btn:hover:not(:disabled) {
  background: #fee2e2;
  color: #dc2626;
}
</style>
