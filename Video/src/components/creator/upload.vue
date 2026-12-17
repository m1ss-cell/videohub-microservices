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
          <span class="nav-page-title">上传视频</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" :disabled="submitting" @click="goCreatHome">
            <ArrowLeft />
            <span>返回创作中心</span>
          </button>
          <button type="button" class="nav-btn" :disabled="submitting" @click="goHome">
            首页
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <div class="page-head">
        <div>
          <h1>发布新视频</h1>
          <p>选择本地视频与封面图、完善标题与简介后，点击「上传并发布视频」统一上传至 OSS。</p>
        </div>
      </div>

      <div class="upload-grid">
        <!-- 左侧：本地视频与封面选择（不自动上传） -->
        <section class="panel-card media-column">
          <div class="field-block">
            <div class="field-head">
              <h2>1. 选择视频文件</h2>
              <span class="field-hint">仅本地预览，点击发布时才上传至 OSS</span>
            </div>

            <div class="video-dropzone">
              <video
                v-if="videoPreviewUrl"
                :src="videoPreviewUrl"
                controls
                preload="metadata"
                class="video-preview"
              ></video>
              <div v-else class="drop-placeholder">
                <span class="placeholder-icon">
                  <VideoCamera />
                </span>
                <strong>点击下方按钮选择本地视频</strong>
                <span>支持 MP4、MOV、WebM 等常见视频格式</span>
              </div>
            </div>

            <div class="upload-action-row">
              <el-upload
                class="inline-uploader"
                :show-file-list="false"
                :auto-upload="false"
                accept="video/*"
                :disabled="submitting"
                :on-change="handleVideoSelect"
              >
                <el-button type="primary" :icon="VideoCamera" :disabled="submitting">
                  {{ selectedVideoFile ? '重新选择视频' : '选择视频文件' }}
                </el-button>
              </el-upload>

              <div v-if="selectedVideoFile" class="file-chip">
                <span class="file-name" :title="selectedVideoFile.name">
                  {{ selectedVideoFile.name }}
                </span>
                <span class="file-size">{{ formatFileSize(selectedVideoFile.size) }}</span>
                <button
                  type="button"
                  class="remove-file-btn"
                  :disabled="submitting"
                  title="移除视频"
                  @click="clearVideoFile"
                >
                  <Close />
                </button>
              </div>
            </div>
          </div>

          <div class="divider"></div>

          <div class="field-block">
            <div class="field-head">
              <h2>2. 选择视频封面</h2>
              <span class="field-hint">推荐 16:9 横图，点击发布时一并上传</span>
            </div>

            <div class="cover-preview-box">
              <img
                v-if="coverPreviewUrl"
                :src="coverPreviewUrl"
                alt="视频封面预览"
                class="cover-preview-img"
              />
              <div v-else class="drop-placeholder compact">
                <span class="placeholder-icon">
                  <Picture />
                </span>
                <strong>选择本地封面图片</strong>
                <span>支持 JPG、PNG、WebP 等格式</span>
              </div>
            </div>

            <div class="upload-action-row">
              <el-upload
                class="inline-uploader"
                :show-file-list="false"
                :auto-upload="false"
                accept="image/*"
                :disabled="submitting"
                :on-change="handleCoverSelect"
              >
                <el-button :icon="Plus" :disabled="submitting">
                  {{ selectedCoverFile ? '重新选择封面' : '选择封面图片' }}
                </el-button>
              </el-upload>

              <div v-if="selectedCoverFile" class="file-chip">
                <span class="file-name" :title="selectedCoverFile.name">
                  {{ selectedCoverFile.name }}
                </span>
                <span class="file-size">{{ formatFileSize(selectedCoverFile.size) }}</span>
                <button
                  type="button"
                  class="remove-file-btn"
                  :disabled="submitting"
                  title="移除封面"
                  @click="clearCoverFile"
                >
                  <Close />
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- 右侧：视频信息表单、真实上传进度与发布按钮 -->
        <section class="panel-card form-column">
          <div class="field-head">
            <h2>3. 填写视频信息</h2>
            <span class="field-hint">全部准备好后再统一上传</span>
          </div>

          <form class="meta-form" @submit.prevent="handleSubmitUpload">
            <div class="form-item">
              <label for="video-title">
                视频标题 <span class="req">*</span>
              </label>
              <input
                id="video-title"
                v-model.trim="video.title"
                type="text"
                maxlength="128"
                class="text-input"
                :disabled="submitting"
                placeholder="请输入吸引人的视频标题（最多 128 字）"
              />
              <span class="char-count">{{ video.title.length }} / 128</span>
            </div>

            <div class="form-item">
              <label for="video-category">视频分区</label>
              <select
                id="video-category"
                v-model="video.category"
                class="text-input"
                :disabled="submitting"
              >
                <option v-for="cat in categoryOptions" :key="cat" :value="cat">
                  {{ cat }}
                </option>
              </select>
            </div>

            <div class="form-item">
              <label for="video-tags">内容标签</label>
              <input
                id="video-tags"
                v-model.trim="video.tags"
                type="text"
                maxlength="200"
                class="text-input"
                :disabled="submitting"
                placeholder="多个标签请用逗号分隔，例如：科普,物理,生活（选填）"
              />
            </div>

            <div class="form-item">
              <label for="video-desc">视频描述</label>
              <textarea
                id="video-desc"
                v-model.trim="video.description"
                rows="4"
                maxlength="255"
                class="textarea-input"
                :disabled="submitting"
                placeholder="介绍一下视频内容、看点或创作背景（选填，最多 255 字）"
              ></textarea>
              <span class="char-count">{{ video.description.length }} / 255</span>
            </div>

            <!-- 首页卡片预览 -->
            <div class="preview-block">
              <span class="preview-label">首页展示效果预览</span>
              <div class="mini-card-preview">
                <div class="mini-thumb">
                  <img
                    v-if="coverPreviewUrl"
                    :src="coverPreviewUrl"
                    alt="封面预览"
                  />
                  <div v-else class="mini-thumb-empty">封面预览</div>
                </div>
                <div class="mini-meta">
                  <div class="mini-title">
                    {{ video.title || '你的视频标题将显示在这里' }}
                  </div>
                  <div class="mini-author">
                    {{ user.nickname || '创作者' }} · 刚刚
                  </div>
                </div>
              </div>
            </div>

            <!-- 准备就绪状态检查 -->
            <div class="checklist">
              <span :class="['check-pill', { done: !!selectedVideoFile }]">
                {{ selectedVideoFile ? '✓ 已选视频' : '○ 待选视频' }}
              </span>
              <span :class="['check-pill', { done: !!selectedCoverFile }]">
                {{ selectedCoverFile ? '✓ 已选封面' : '○ 待选封面' }}
              </span>
              <span :class="['check-pill', { done: !!video.title.trim() }]">
                {{ video.title.trim() ? '✓ 已填标题' : '○ 待填标题' }}
              </span>
            </div>

            <!-- 真实上传进度面板 -->
            <div v-if="showProgress" class="progress-panel">
              <div class="progress-header">
                <span class="progress-stage">{{ uploadStageText }}</span>
                <span class="progress-bytes">
                  {{ formatFileSize(uploadedBytes) }} / {{ formatFileSize(totalBytes) }}
                </span>
              </div>
              <el-progress
                :percentage="uploadPercent"
                :stroke-width="12"
                :status="progressStatus"
              />
            </div>

            <div class="submit-row">
              <button
                type="button"
                class="secondary-btn"
                :disabled="submitting"
                @click="goCreatHome"
              >
                取消
              </button>
              <button
                type="submit"
                class="primary-btn"
                :disabled="submitting"
              >
                <UploadFilled />
                <span>{{ submitting ? '正在上传中...' : '上传并发布视频' }}</span>
              </button>
            </div>
          </form>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  Close,
  Picture,
  Plus,
  UploadFilled,
  VideoCamera,
} from "@element-plus/icons-vue";
import { useUserInfoStore } from "@/stores/userInfo";
import { uploadMediaFileService, uploadVideoService } from "@/api/video";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const categoryOptions = [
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

const user = ref({});
const video = ref({
  title: "",
  description: "",
  category: "综合",
  tags: "",
});

const selectedVideoFile = ref(null);
const selectedCoverFile = ref(null);
const videoPreviewUrl = ref("");
const coverPreviewUrl = ref("");

const submitting = ref(false);
const showProgress = ref(false);
const uploadPercent = ref(0);
const progressStatus = ref("");
const uploadStageText = ref("");
const uploadedBytes = ref(0);
const totalBytes = ref(0);

function formatFileSize(bytes) {
  const num = Number(bytes) || 0;
  if (num < 1024) return `${num} B`;
  if (num < 1024 * 1024) return `${(num / 1024).toFixed(1)} KB`;
  if (num < 1024 * 1024 * 1024) return `${(num / (1024 * 1024)).toFixed(2)} MB`;
  return `${(num / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

function revokeUrl(url) {
  if (url) {
    URL.revokeObjectURL(url);
  }
}

function handleVideoSelect(uploadFile) {
  const raw = uploadFile?.raw;
  if (!raw) return;
  revokeUrl(videoPreviewUrl.value);
  selectedVideoFile.value = raw;
  videoPreviewUrl.value = URL.createObjectURL(raw);
  showProgress.value = false;
  uploadPercent.value = 0;
  progressStatus.value = "";
}

function clearVideoFile() {
  revokeUrl(videoPreviewUrl.value);
  videoPreviewUrl.value = "";
  selectedVideoFile.value = null;
}

function handleCoverSelect(uploadFile) {
  const raw = uploadFile?.raw;
  if (!raw) return;
  revokeUrl(coverPreviewUrl.value);
  selectedCoverFile.value = raw;
  coverPreviewUrl.value = URL.createObjectURL(raw);
  showProgress.value = false;
  uploadPercent.value = 0;
  progressStatus.value = "";
}

function clearCoverFile() {
  revokeUrl(coverPreviewUrl.value);
  coverPreviewUrl.value = "";
  selectedCoverFile.value = null;
}

async function handleSubmitUpload() {
  if (submitting.value) return;
  if (!selectedVideoFile.value) {
    ElMessage.warning("请先选择要上传的视频文件");
    return;
  }
  if (!selectedCoverFile.value) {
    ElMessage.warning("请先选择视频封面图片");
    return;
  }
  if (!video.value.title.trim()) {
    ElMessage.warning("请填写视频标题");
    return;
  }

  const coverFile = selectedCoverFile.value;
  const videoFile = selectedVideoFile.value;
  const combinedTotal = coverFile.size + videoFile.size;

  submitting.value = true;
  showProgress.value = true;
  progressStatus.value = "";
  totalBytes.value = combinedTotal;
  uploadedBytes.value = 0;
  uploadPercent.value = 0;

  try {
    // 1. 上传封面图片（真实字节进度）
    uploadStageText.value = "正在上传封面图片...";
    const coverRes = await uploadMediaFileService(coverFile, (evt) => {
      const loaded = Math.min(evt.loaded || 0, coverFile.size);
      uploadedBytes.value = loaded;
      if (combinedTotal > 0) {
        uploadPercent.value = Math.min(95, Math.round((loaded / combinedTotal) * 95));
      }
    });

    if (coverRes.code !== 0 || !coverRes.data) {
      throw new Error(coverRes.message || "封面图片上传失败");
    }
    const coverUrl = coverRes.data;
    uploadedBytes.value = coverFile.size;

    // 2. 上传视频文件（真实字节进度）
    uploadStageText.value = "正在上传视频文件...";
    const videoRes = await uploadMediaFileService(videoFile, (evt) => {
      const currentVideoLoaded = Math.min(evt.loaded || 0, videoFile.size);
      const totalLoaded = coverFile.size + currentVideoLoaded;
      uploadedBytes.value = totalLoaded;
      if (combinedTotal > 0) {
        const pct = Math.round((totalLoaded / combinedTotal) * 95);
        uploadPercent.value = Math.min(95, pct);
        if (currentVideoLoaded >= videoFile.size) {
          uploadStageText.value = "文件传输完成，正在同步至 OSS...";
        }
      }
    });

    if (videoRes.code !== 0 || !videoRes.data) {
      throw new Error(videoRes.message || "视频文件上传失败");
    }
    const videoUrl = videoRes.data;
    uploadedBytes.value = combinedTotal;
    uploadPercent.value = 97;

    // 3. 保存视频记录到数据库
    uploadStageText.value = "正在保存视频信息...";
    await uploadVideoService({
      title: video.value.title.trim(),
      description: video.value.description.trim() || video.value.title.trim(),
      filePath: videoUrl,
      coverImg: coverUrl,
      uploaderId: user.value.userId,
      category: video.value.category || "综合",
      tags: video.value.tags.trim(),
    });

    uploadPercent.value = 100;
    progressStatus.value = "success";
    uploadStageText.value = "上传并发布成功！";
    ElMessage.success("发布视频成功");
    await router.push("/CreatHome");
  } catch (err) {
    progressStatus.value = "exception";
    uploadStageText.value = err?.message || "上传失败，请重试";
    ElMessage.error(err?.message || "上传失败，请检查网络或 OSS 配置后重试");
  } finally {
    submitting.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goCreatHome() {
  router.push("/CreatHome");
}

onMounted(() => {
  user.value = userInfoStore.info || {};
});

onBeforeUnmount(() => {
  revokeUrl(videoPreviewUrl.value);
  revokeUrl(coverPreviewUrl.value);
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
  max-width: 1180px;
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

.nav-btn:hover:not(:disabled) {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f4f7ff;
}

.nav-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.main-content {
  max-width: 1180px;
  margin: 0 auto;
  padding: 26px 24px 56px;
}

.page-head {
  margin-bottom: 22px;
}

.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 750;
}

.page-head p {
  margin: 6px 0 0;
  font-size: 14px;
  color: #64748b;
}

.upload-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 24px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
}

.field-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.field-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.field-hint {
  font-size: 12.5px;
  color: #7c8aa5;
}

.video-dropzone,
.cover-preview-box {
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 12px;
  border: 1.5px dashed #cfd9eb;
  background: #f8faff;
  overflow: hidden;
  display: grid;
  place-items: center;
}

.video-preview {
  width: 100%;
  height: 100%;
  background: #000;
  display: block;
}

.cover-preview-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.drop-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px;
  text-align: center;
  color: #64748b;
}

.drop-placeholder strong {
  font-size: 14px;
  color: #2c3a54;
}

.drop-placeholder span {
  font-size: 12.5px;
}

.placeholder-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #eaf0ff;
  color: #315fea;
  display: grid;
  place-items: center;
}

.placeholder-icon svg {
  width: 22px;
  height: 22px;
}

.upload-action-row {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.file-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
  padding: 6px 10px 6px 12px;
  border-radius: 999px;
  background: #f1f5fb;
  border: 1px solid #dce3ef;
  font-size: 12.5px;
  color: #2c3a54;
}

.file-name {
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 600;
}

.file-size {
  color: #6b7a99;
  flex-shrink: 0;
}

.remove-file-btn {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #7c8aa5;
  cursor: pointer;
}

.remove-file-btn:hover:not(:disabled) {
  background: #e2e8f4;
  color: #c93b4b;
}

.remove-file-btn svg {
  width: 12px;
  height: 12px;
}

.divider {
  height: 1px;
  background: #eef2f8;
  margin: 22px 0;
}

.meta-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-item label {
  font-size: 13.5px;
  font-weight: 650;
  color: #2c3a54;
}

.req {
  color: #e14455;
}

.text-input,
.textarea-input {
  width: 100%;
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  font: inherit;
  font-size: 14px;
  color: #17223a;
  outline: none;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.text-input:focus,
.textarea-input:focus {
  background: #fff;
  border-color: #315fea;
}

.textarea-input {
  resize: vertical;
}

.char-count {
  align-self: flex-end;
  font-size: 12px;
  color: #8b98b2;
}

.preview-block {
  padding: 14px;
  border-radius: 12px;
  background: #f6f8fc;
  border: 1px solid #e9eef7;
}

.preview-label {
  display: block;
  font-size: 12px;
  font-weight: 650;
  color: #6b7a99;
  margin-bottom: 10px;
}

.mini-card-preview {
  display: grid;
  grid-template-columns: 128px minmax(0, 1fr);
  gap: 12px;
  background: #fff;
  padding: 8px;
  border-radius: 10px;
  border: 1px solid #e4eaf4;
}

.mini-thumb {
  width: 128px;
  aspect-ratio: 16 / 9;
  border-radius: 7px;
  overflow: hidden;
  background: #17223a;
}

.mini-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.mini-thumb-empty {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  font-size: 12px;
  color: #9aa8c4;
}

.mini-meta {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-width: 0;
}

.mini-title {
  font-size: 13.5px;
  font-weight: 650;
  color: #17223a;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.mini-author {
  font-size: 12px;
  color: #7c8aa5;
}

.checklist {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.check-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 999px;
  background: #f1f5fb;
  color: #7c8aa5;
}

.check-pill.done {
  background: #eaf8f0;
  color: #16794c;
}

/* 真实进度面板 */
.progress-panel {
  padding: 14px 16px;
  border-radius: 12px;
  background: #f5f8ff;
  border: 1px solid #d5e0fa;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.progress-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
}

.progress-stage {
  font-weight: 650;
  color: #17223a;
}

.progress-bytes {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  color: #4c5a73;
  font-size: 12.5px;
}

.submit-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 6px;
}

.secondary-btn,
.primary-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 10px 20px;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.18s ease;
}

.secondary-btn {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #4c5a73;
}

.secondary-btn:hover:not(:disabled) {
  background: #f4f7fc;
}

.primary-btn {
  border: none;
  background: #315fea;
  color: #fff;
  box-shadow: 0 6px 16px rgba(49, 95, 234, 0.24);
}

.primary-btn svg {
  width: 16px;
  height: 16px;
}

.primary-btn:hover:not(:disabled) {
  background: #254ecb;
}

.primary-btn:disabled,
.secondary-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

@media (max-width: 900px) {
  .upload-grid {
    grid-template-columns: 1fr;
  }
}
</style>
