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
          <span class="nav-page-title">我的作品管理</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goCreatHome">
            <ArrowLeft />
            <span>返回创作中心</span>
          </button>
          <button type="button" class="nav-btn primary" @click="goUpload">
            <UploadFilled />
            <span>发布新视频</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <div class="toolbar">
        <div class="title-group">
          <h1>{{ flag === 0 ? '作品管理与数据分析' : '作品管理与评论互动' }}</h1>
          <span v-if="!loading" class="count-pill">共 {{ filteredVideos.length }} 个作品</span>
        </div>

        <div class="toolbar-right">
          <!-- 上下架筛选 -->
          <div class="status-filter" role="group" aria-label="状态筛选">
            <button
              type="button"
              :class="['filter-btn', { active: shelfFilter === 'all' }]"
              @click="shelfFilter = 'all'"
            >
              全部
            </button>
            <button
              type="button"
              :class="['filter-btn', { active: shelfFilter === 'published' }]"
              @click="shelfFilter = 'published'"
            >
              上架中
            </button>
            <button
              type="button"
              :class="['filter-btn', { active: shelfFilter === 'offshelf' }]"
              @click="shelfFilter = 'offshelf'"
            >
              已下架
            </button>
          </div>

          <div class="mode-switch" role="group" aria-label="功能模式">
            <button
              type="button"
              :class="['mode-btn', { active: flag === 0 }]"
              @click="switchMode(0)"
            >
              数据分析
            </button>
            <button
              type="button"
              :class="['mode-btn', { active: flag === 1 }]"
              @click="switchMode(1)"
            >
              评论管理
            </button>
          </div>

          <div class="search-box">
            <Search class="search-icon" />
            <input
              v-model.trim="keyword"
              type="text"
              placeholder="搜索标题、分区或标签..."
            />
          </div>
        </div>
      </div>

      <!-- 骨架屏 -->
      <div v-if="loading" class="video-grid">
        <div v-for="n in 6" :key="n" class="video-card skeleton-card">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="image" class="skeleton-thumb" />
              <div class="skeleton-body">
                <el-skeleton-item variant="h3" style="width: 80%; height: 18px;" />
                <el-skeleton-item variant="text" style="width: 45%; margin-top: 10px;" />
              </div>
            </template>
          </el-skeleton>
        </div>
      </div>

      <!-- 空状态 -->
      <div v-else-if="filteredVideos.length === 0" class="empty-card">
        <el-empty
          :description="
            keyword || shelfFilter !== 'all'
              ? '未找到匹配筛选条件的作品'
              : '你还没有发布任何视频作品'
          "
        >
          <el-button
            v-if="keyword || shelfFilter !== 'all'"
            @click="resetFilters"
          >
            清空筛选条件
          </el-button>
          <el-button v-else type="primary" @click="goUpload">立即上传视频</el-button>
        </el-empty>
      </div>

      <!-- 作品网格 -->
      <div v-else class="video-grid">
        <article
          v-for="video in filteredVideos"
          :key="video.videoId"
          :class="['video-card', { 'is-offshelf': Number(video.status) === 1 }]"
        >
          <div class="thumb-wrap" @click="previewVideo(video.videoId)" title="点击预览播放">
            <img
              :src="video.coverImg || defaultAvatar"
              :alt="video.title || '视频封面'"
              class="thumb-img"
              loading="lazy"
              @error="onCoverError"
            />
            <span class="play-overlay" aria-hidden="true">
              <span class="play-badge"><CaretRight /></span>
            </span>

            <div class="top-badges">
              <span :class="['shelf-chip', Number(video.status) === 1 ? 'offshelf' : 'published']">
                {{ Number(video.status) === 1 ? '已下架' : '上架中' }}
              </span>
              <span v-if="video.category" class="cat-chip">{{ video.category }}</span>
              <span v-if="video.hlsStatus === 'READY'" class="hls-chip">HLS</span>
            </div>

            <span v-if="video.formattedDate" class="date-chip">
              <Clock />
              <span>{{ video.formattedDate }}</span>
            </span>
          </div>

          <div class="card-body">
            <h3 class="video-title" :title="video.title" @click="previewVideo(video.videoId)">
              {{ video.title || '未命名视频' }}
            </h3>
            <p v-if="video.description" class="video-desc" :title="video.description">
              {{ video.description }}
            </p>

            <div v-if="parseTags(video.tags).length > 0" class="tags-row">
              <span v-for="tag in parseTags(video.tags)" :key="tag" class="tag-pill">
                #{{ tag }}
              </span>
            </div>

            <div class="card-actions">
              <button
                type="button"
                :class="['card-btn', flag === 0 ? 'primary' : 'secondary']"
                @click="viewDetails(video.videoId)"
              >
                <DataAnalysis />
                <span>查看数据</span>
              </button>
              <button
                type="button"
                :class="['card-btn', flag === 1 ? 'primary' : 'secondary']"
                @click="viewComments(video.videoId)"
              >
                <ChatLineRound />
                <span>评论管理</span>
              </button>
            </div>

            <div class="manage-actions">
              <button
                type="button"
                class="manage-btn edit"
                :disabled="busyId === video.videoId"
                @click="openEditDialog(video)"
              >
                <Edit />
                <span>编辑</span>
              </button>

              <button
                type="button"
                :class="['manage-btn', Number(video.status) === 1 ? 'publish' : 'offshelf']"
                :disabled="busyId === video.videoId"
                @click="toggleVideoShelf(video)"
              >
                <VideoPlay v-if="Number(video.status) === 1" />
                <Hide v-else />
                <span>{{ Number(video.status) === 1 ? '重新上架' : '下架作品' }}</span>
              </button>

              <button
                type="button"
                class="manage-btn delete"
                :disabled="busyId === video.videoId"
                @click="confirmDeleteVideo(video)"
              >
                <Delete />
                <span>删除</span>
              </button>
            </div>
          </div>
        </article>
      </div>
    </main>

    <!-- 编辑作品信息弹窗 -->
    <el-dialog
      v-model="editDialogVisible"
      title="编辑作品信息"
      width="560px"
      :close-on-click-modal="false"
      @closed="resetEditCoverPreview"
    >
      <form class="edit-form" @submit.prevent="submitEditVideo">
        <div class="edit-cover-row">
          <div class="edit-cover-preview">
            <img
              :src="editCoverPreviewUrl || editForm.coverImg || defaultAvatar"
              alt="作品封面预览"
              @error="onCoverError"
            />
          </div>
          <div class="edit-cover-side">
            <span class="cover-label">作品封面</span>
            <p class="cover-tip">支持更换 JPG、PNG、WebP 横版封面，保存时自动上传并清理旧封面。</p>
            <el-upload
              :show-file-list="false"
              :auto-upload="false"
              accept="image/*"
              :disabled="editSaving"
              :on-change="handleEditCoverSelect"
            >
              <el-button size="small" :icon="Picture" :disabled="editSaving">
                {{ editCoverFile ? '重新选择封面' : '更换封面图片' }}
              </el-button>
            </el-upload>
          </div>
        </div>

        <div class="form-field">
          <label for="edit-title">作品标题 <span class="req">*</span></label>
          <input
            id="edit-title"
            v-model.trim="editForm.title"
            type="text"
            maxlength="128"
            class="field-input"
            placeholder="请输入视频标题（最多 128 字）"
          />
          <span class="char-counter">{{ editForm.title.length }} / 128</span>
        </div>

        <div class="form-row-2">
          <div class="form-field">
            <label for="edit-category">视频分区</label>
            <select id="edit-category" v-model="editForm.category" class="field-input">
              <option v-for="cat in mergedCategories" :key="cat" :value="cat">
                {{ cat }}
              </option>
            </select>
          </div>

          <div class="form-field">
            <label for="edit-status">展示状态</label>
            <select id="edit-status" v-model.number="editForm.status" class="field-input">
              <option :value="0">上架中（公开推荐）</option>
              <option :value="1">已下架（仅自己可见）</option>
            </select>
          </div>
        </div>

        <div class="form-field">
          <label for="edit-tags">内容标签</label>
          <input
            id="edit-tags"
            v-model.trim="editForm.tags"
            type="text"
            maxlength="200"
            class="field-input"
            placeholder="多个标签用逗号分隔，例如：科普,物理,生活"
          />
        </div>

        <div class="form-field">
          <label for="edit-desc">作品简介</label>
          <textarea
            id="edit-desc"
            v-model.trim="editForm.description"
            rows="3"
            maxlength="255"
            class="field-input textarea"
            placeholder="填写视频简介（最多 255 字）"
          ></textarea>
          <span class="char-counter">{{ editForm.description.length }} / 255</span>
        </div>
      </form>

      <template #footer>
        <el-button :disabled="editSaving" @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="submitEditVideo">
          保存修改
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  ChatLineRound,
  Clock,
  DataAnalysis,
  Delete,
  Edit,
  Hide,
  Picture,
  Search,
  UploadFilled,
  VideoPlay,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  deleteVideoService,
  updateVideoService,
  updateVideoStatusService,
  uploadMediaFileService,
  videoGetByUserIdService,
} from "@/api/video";

const BASE_CATEGORIES = [
  "综合",
  "科普知识",
  "游戏电竞",
  "影视解说",
  "数码科技",
  "生活健康",
  "美食探店",
  "社会人文",
  "音乐娱乐",
  "魔术才艺",
];

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const myVideos = ref([]);
const loading = ref(true);
const flag = ref(0);
const keyword = ref("");
const shelfFilter = ref("all");
const busyId = ref(null);

const editDialogVisible = ref(false);
const editSaving = ref(false);
const editCoverFile = ref(null);
const editCoverPreviewUrl = ref("");
const editForm = ref({
  videoId: null,
  title: "",
  description: "",
  category: "综合",
  tags: "",
  coverImg: "",
  status: 0,
});

const mergedCategories = computed(() => {
  const cur = editForm.value.category;
  if (cur && !BASE_CATEGORIES.includes(cur)) {
    return [cur, ...BASE_CATEGORIES];
  }
  return BASE_CATEGORIES;
});

function formatDate(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime);
  return str.length >= 10 ? str.substring(0, 10) : str;
}

function parseTags(raw) {
  if (!raw) return [];
  return String(raw)
    .split(/[,，、\s#]+/)
    .map((s) => s.trim())
    .filter(Boolean)
    .slice(0, 4);
}

const filteredVideos = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return myVideos.value.filter((v) => {
    const isOff = Number(v.status) === 1;
    if (shelfFilter.value === "published" && isOff) return false;
    if (shelfFilter.value === "offshelf" && !isOff) return false;
    if (!kw) return true;
    return (
      (v.title || "").toLowerCase().includes(kw) ||
      (v.description || "").toLowerCase().includes(kw) ||
      (v.category || "").toLowerCase().includes(kw) ||
      (v.tags || "").toLowerCase().includes(kw)
    );
  });
});

function resetFilters() {
  keyword.value = "";
  shelfFilter.value = "all";
}

function onCoverError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function switchMode(nextFlag) {
  flag.value = nextFlag;
  router.replace({ path: "/myVideo", query: { flag: nextFlag } });
}

function viewDetails(videoId) {
  router.push({ path: "/data", query: { videoId } });
}

function viewComments(videoId) {
  router.push({ path: "/comment", query: { videoId } });
}

function previewVideo(videoId) {
  window.open(
    `/Videopage?videoId=${videoId}&source=${encodeURIComponent("个人主页")}`,
    "_blank"
  );
}

function openEditDialog(video) {
  resetEditCoverPreview();
  editForm.value = {
    videoId: video.videoId,
    title: video.title || "",
    description: video.description || "",
    category: video.category || "综合",
    tags: video.tags || "",
    coverImg: video.coverImg || "",
    status: Number(video.status) === 1 ? 1 : 0,
  };
  editDialogVisible.value = true;
}

function handleEditCoverSelect(uploadFile) {
  const raw = uploadFile?.raw;
  if (!raw) return;
  resetEditCoverPreview();
  editCoverFile.value = raw;
  editCoverPreviewUrl.value = URL.createObjectURL(raw);
}

function resetEditCoverPreview() {
  if (editCoverPreviewUrl.value) {
    URL.revokeObjectURL(editCoverPreviewUrl.value);
    editCoverPreviewUrl.value = "";
  }
  editCoverFile.value = null;
}

async function submitEditVideo() {
  if (editSaving.value) return;
  if (!editForm.value.title.trim()) {
    ElMessage.warning("请填写作品标题");
    return;
  }

  editSaving.value = true;
  try {
    let nextCoverUrl = editForm.value.coverImg;
    if (editCoverFile.value) {
      const uploadRes = await uploadMediaFileService(editCoverFile.value);
      if (uploadRes?.code !== 0 || !uploadRes.data) {
        throw new Error(uploadRes?.message || "新封面上传失败");
      }
      nextCoverUrl = uploadRes.data;
    }

    const payload = {
      videoId: editForm.value.videoId,
      title: editForm.value.title.trim(),
      description: editForm.value.description.trim(),
      category: editForm.value.category || "综合",
      tags: editForm.value.tags.trim(),
      coverImg: nextCoverUrl,
      status: editForm.value.status,
    };

    const res = await updateVideoService(payload);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "更新作品失败");
      return;
    }

    const updated = res.data || payload;
    const idx = myVideos.value.findIndex((v) => v.videoId === payload.videoId);
    if (idx !== -1) {
      myVideos.value[idx] = {
        ...myVideos.value[idx],
        ...updated,
        formattedDate: formatDate(updated.uploadTime || myVideos.value[idx].uploadTime),
      };
    }

    editDialogVisible.value = false;
    ElMessage.success("作品信息已更新");
  } catch (err) {
    ElMessage.error(err?.message || "保存失败，请稍后重试");
  } finally {
    editSaving.value = false;
  }
}

async function toggleVideoShelf(video) {
  const nextStatus = Number(video.status) === 1 ? 0 : 1;
  const actionText = nextStatus === 1 ? "下架" : "重新上架";
  if (nextStatus === 1) {
    try {
      await ElMessageBox.confirm(
        `下架后，《${video.title}》将从首页推荐、搜索结果及关注动态中隐藏，仅你自己可见。确认下架吗？`,
        "下架作品确认",
        {
          confirmButtonText: "确认下架",
          cancelButtonText: "取消",
          type: "warning",
        }
      );
    } catch {
      return;
    }
  }

  busyId.value = video.videoId;
  try {
    const res = await updateVideoStatusService(video.videoId, nextStatus);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || `${actionText}失败`);
      return;
    }
    video.status = nextStatus;
    ElMessage.success(nextStatus === 1 ? "作品已下架" : "作品已重新上架");
  } finally {
    busyId.value = null;
  }
}

async function confirmDeleteVideo(video) {
  try {
    await ElMessageBox.confirm(
      `确定永久删除作品《${video.title}》吗？删除后将同步清理该作品的评论、弹幕及云端 OSS 视频与封面对象，此操作不可恢复。`,
      "删除作品确认",
      {
        confirmButtonText: "永久删除",
        cancelButtonText: "取消",
        type: "error",
      }
    );
  } catch {
    return;
  }

  busyId.value = video.videoId;
  try {
    const res = await deleteVideoService(video.videoId);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "删除作品失败");
      return;
    }
    myVideos.value = myVideos.value.filter((v) => v.videoId !== video.videoId);
    ElMessage.success("作品及关联云端媒体已清理删除");
  } finally {
    busyId.value = null;
  }
}

function goHome() {
  router.push("/home");
}

function goCreatHome() {
  router.push("/CreatHome");
}

function goUpload() {
  router.push("/upload");
}

watch(
  () => route.query.flag,
  (val) => {
    flag.value = Number(val) === 1 ? 1 : 0;
  },
  { immediate: true }
);

async function loadMyVideos() {
  const userId = userInfoStore.info?.userId;
  if (!userId) {
    loading.value = false;
    return;
  }
  loading.value = true;
  try {
    const result = await videoGetByUserIdService(userId);
    const list = Array.isArray(result?.data) ? result.data : [];
    myVideos.value = list.map((item) => ({
      ...item,
      status: Number(item.status) === 1 ? 1 : 0,
      formattedDate: formatDate(item.uploadTime),
    }));
  } finally {
    loading.value = false;
  }
}

onMounted(loadMyVideos);

onBeforeUnmount(() => {
  resetEditCoverPreview();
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
  max-width: 1240px;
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

.nav-btn.primary {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.nav-btn.primary:hover {
  background: #254ecb;
  color: #fff;
}

.main-content {
  max-width: 1240px;
  margin: 0 auto;
  padding: 26px 24px 56px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 22px;
  flex-wrap: wrap;
}

.title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.title-group h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 750;
}

.count-pill {
  font-size: 12px;
  font-weight: 650;
  color: #4c5a73;
  background: #e9eef7;
  padding: 4px 10px;
  border-radius: 999px;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.status-filter,
.mode-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #e9eef7;
  border: 1px solid #dce3ef;
}

.filter-btn,
.mode-btn {
  border: none;
  background: transparent;
  color: #4c5a73;
  font-size: 12.5px;
  font-weight: 650;
  padding: 6px 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.filter-btn.active,
.mode-btn.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.search-box {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 0 12px;
  height: 36px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #fff;
}

.search-icon {
  width: 15px;
  height: 15px;
  color: #7c8aa5;
}

.search-box input {
  border: none;
  outline: none;
  background: transparent;
  font-size: 13.5px;
  color: #17223a;
  width: 180px;
}

.video-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.video-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.video-card.is-offshelf {
  border-color: #fde68a;
  background: #fffdf7;
}

.video-card:hover {
  transform: translateY(-3px);
  border-color: #c2d2fa;
  box-shadow: 0 12px 24px rgba(23, 34, 58, 0.08);
}

.thumb-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #17223a;
  overflow: hidden;
  cursor: pointer;
}

.thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.35s ease;
}

.video-card.is-offshelf .thumb-img {
  opacity: 0.78;
}

.video-card:hover .thumb-img {
  transform: scale(1.05);
}

.play-overlay {
  position: absolute;
  inset: 0;
  background: rgba(12, 20, 38, 0.36);
  display: grid;
  place-items: center;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.thumb-wrap:hover .play-overlay {
  opacity: 1;
}

.play-badge {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: rgba(49, 95, 234, 0.92);
  color: #fff;
  display: grid;
  place-items: center;
}

.play-badge svg {
  width: 22px;
  height: 22px;
  margin-left: 2px;
}

.top-badges {
  position: absolute;
  top: 10px;
  left: 10px;
  right: 10px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  pointer-events: none;
}

.shelf-chip,
.cat-chip,
.hls-chip {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 6px;
  backdrop-filter: blur(6px);
}

.shelf-chip.published {
  background: rgba(16, 185, 129, 0.88);
  color: #fff;
}

.shelf-chip.offshelf {
  background: rgba(217, 119, 6, 0.92);
  color: #fff;
}

.cat-chip {
  background: rgba(15, 23, 42, 0.72);
  color: #f1f5ff;
}

.hls-chip {
  margin-left: auto;
  background: rgba(49, 95, 234, 0.88);
  color: #fff;
}

.date-chip {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 8px;
  border-radius: 6px;
  background: rgba(12, 20, 38, 0.72);
  color: #f1f5ff;
  font-size: 11px;
}

.date-chip svg {
  width: 12px;
  height: 12px;
}

.card-body {
  padding: 14px 16px 16px;
  display: flex;
  flex-direction: column;
  flex: 1;
}

.video-title {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.45;
  color: #17223a;
  cursor: pointer;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.9em;
}

.video-title:hover {
  color: #254ecb;
}

.video-desc {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: #6b7a99;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tags-row {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.tag-pill {
  font-size: 11px;
  font-weight: 600;
  color: #52627f;
  background: #f1f5fb;
  padding: 2px 7px;
  border-radius: 999px;
}

.card-actions {
  margin-top: auto;
  padding-top: 12px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.card-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 10px;
  border-radius: 9px;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.18s ease;
}

.card-btn svg {
  width: 14px;
  height: 14px;
}

.card-btn.primary {
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
}

.card-btn.primary:hover {
  background: #254ecb;
}

.card-btn.secondary {
  border: 1px solid #dce3ef;
  background: #f8faff;
  color: #3f4f6b;
}

.card-btn.secondary:hover {
  border-color: #bfd1fb;
  background: #eef3ff;
  color: #254ecb;
}

.manage-actions {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed #e7edf7;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
}

.manage-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 6px 8px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 650;
  cursor: pointer;
  border: 1px solid #e2e8f3;
  background: #fff;
  color: #475569;
  transition: all 0.16s ease;
}

.manage-btn svg {
  width: 13px;
  height: 13px;
}

.manage-btn.edit:hover:not(:disabled) {
  border-color: #bfd1fb;
  background: #eef3ff;
  color: #254ecb;
}

.manage-btn.offshelf:hover:not(:disabled) {
  border-color: #fcd34d;
  background: #fffbeb;
  color: #b45309;
}

.manage-btn.publish {
  border-color: #bbf7d0;
  background: #f0fdf4;
  color: #15803d;
}

.manage-btn.publish:hover:not(:disabled) {
  background: #dcfce7;
}

.manage-btn.delete:hover:not(:disabled) {
  border-color: #fecdd3;
  background: #fff1f2;
  color: #e11d48;
}

.manage-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

/* 编辑弹窗样式 */
.edit-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.edit-cover-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px;
  border-radius: 12px;
  background: #f8faff;
  border: 1px solid #e4eaf4;
}

.edit-cover-preview {
  width: 160px;
  aspect-ratio: 16 / 9;
  border-radius: 8px;
  overflow: hidden;
  background: #17223a;
  flex-shrink: 0;
}

.edit-cover-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.edit-cover-side {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.cover-label {
  font-size: 13.5px;
  font-weight: 700;
  color: #17223a;
}

.cover-tip {
  margin: 0;
  font-size: 12px;
  color: #6b7a99;
  line-height: 1.45;
}

.form-row-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.form-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-field label {
  font-size: 13px;
  font-weight: 650;
  color: #2c3a54;
}

.req {
  color: #e11d48;
}

.field-input {
  width: 100%;
  padding: 9px 12px;
  border-radius: 9px;
  border: 1px solid #d7dfed;
  background: #fbfcff;
  font: inherit;
  font-size: 13.5px;
  color: #17223a;
  outline: none;
}

.field-input:focus {
  background: #fff;
  border-color: #315fea;
}

.field-input.textarea {
  resize: vertical;
}

.char-counter {
  align-self: flex-end;
  font-size: 11.5px;
  color: #8b98b2;
}

.skeleton-card:hover {
  transform: none;
  box-shadow: none;
  border-color: #e4eaf4;
}

.skeleton-thumb {
  width: 100%;
  aspect-ratio: 16 / 9;
  height: auto;
}

.skeleton-body {
  padding: 14px 16px 16px;
}

.empty-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 40px 20px;
}

@media (max-width: 960px) {
  .video-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .video-grid {
    grid-template-columns: 1fr;
  }
  .form-row-2 {
    grid-template-columns: 1fr;
  }
}
</style>
