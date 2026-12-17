<template>
  <div class="ad-page">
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
          <span class="nav-page-title">投放广告</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goAdvertiser">
            <ArrowLeft />
            <span>返回广告中心</span>
          </button>
          <button type="button" class="nav-btn primary-soft" @click="goMyAds">
            <DataAnalysis />
            <span>我的广告</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 广告位额度提示条 -->
      <section :class="['quota-banner', adSlotCount === 0 ? 'warning' : 'ready']">
        <div class="quota-left">
          <span class="quota-icon">
            <Ticket />
          </span>
          <div>
            <div class="quota-title">
              {{ user.nickname || '广告主' }}，当前可用广告位：<strong>{{ adSlotCount }}</strong> 个
            </div>
            <p class="quota-desc">
              {{
                adSlotCount === 0
                  ? '广告位额度不足，请先购买广告位后再提交投放。'
                  : '每次投放将消耗 1 个可用广告位，广告上线后将参与首页轮播展示。'
              }}
            </p>
          </div>
        </div>

        <button type="button" class="quota-btn" @click="goPlacement">
          <ShoppingBag />
          <span>{{ adSlotCount === 0 ? '立即购买广告位' : '继续购买广告位' }}</span>
        </button>
      </section>

      <div class="placement-grid">
        <!-- 左侧：封面上传与轮播预览 -->
        <section class="panel-card">
          <div class="field-head">
            <h2>1. 广告封面素材</h2>
            <span class="field-hint">推荐 16:9 高清横图</span>
          </div>

          <div class="cover-box">
            <img
              v-if="ad.coverImg"
              :src="ad.coverImg"
              alt="广告封面预览"
              class="cover-img"
            />
            <div v-else class="cover-empty">
              <span class="empty-icon"><Picture /></span>
              <strong>点击下方按钮上传广告封面</strong>
              <span>清晰的视觉海报能显著提升点击率</span>
            </div>
          </div>

          <div class="upload-row">
            <el-upload
              class="inline-uploader"
              :show-file-list="false"
              :auto-upload="true"
              action="/api/upload"
              name="file"
              accept="image/*"
              :before-upload="beforeUpload"
              :on-success="uploadAvatarSuccess"
              :on-error="onUploadError"
            >
              <el-button type="primary" :icon="Plus" :loading="uploading">
                {{ ad.coverImg ? '更换广告封面' : '选择封面图片' }}
              </el-button>
            </el-upload>
            <span v-if="ad.coverImg" class="ok-text">封面已上传</span>
          </div>

          <!-- 首页轮播卡片效果预览 -->
          <div class="live-preview">
            <span class="preview-label">首页精选推广轮播预览</span>
            <div class="banner-preview">
              <div class="banner-preview-media">
                <img v-if="ad.coverImg" :src="ad.coverImg" alt="预览" />
                <div v-else class="banner-preview-empty">海报区域</div>
                <span class="banner-tag">广告</span>
              </div>
              <div class="banner-preview-copy">
                <span class="banner-pill">推广精选</span>
                <h4>{{ ad.title || '广告标题将显示在这里' }}</h4>
                <span class="banner-cta">查看详情 →</span>
              </div>
            </div>
          </div>
        </section>

        <!-- 右侧：投放信息表单 -->
        <section class="panel-card">
          <div class="field-head">
            <h2>2. 投放信息设置</h2>
            <span class="field-hint">填写完整后即可上线</span>
          </div>

          <form class="ad-form" @submit.prevent="handleUpload">
            <div class="form-item">
              <label for="ad-title">广告标题 <span class="req">*</span></label>
              <input
                id="ad-title"
                v-model.trim="ad.title"
                type="text"
                maxlength="100"
                class="text-input"
                placeholder="请输入简洁有力的推广标题"
              />
            </div>

            <div class="form-item">
              <label for="ad-url">跳转网址 <span class="req">*</span></label>
              <input
                id="ad-url"
                v-model.trim="ad.filePath"
                type="url"
                class="text-input"
                placeholder="https://example.com/..."
              />
              <span class="url-hint">用户点击广告后将在新标签页打开该落地页链接</span>
            </div>

            <div class="submit-row">
              <button type="button" class="secondary-btn" @click="goAdvertiser">
                取消
              </button>
              <button
                type="submit"
                class="primary-btn"
                :disabled="submitting || uploading || adSlotCount === 0"
              >
                <Promotion />
                <span>{{ submitting ? '正在投放...' : '确认投放广告' }}</span>
              </button>
            </div>
          </form>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup>
import { onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  DataAnalysis,
  Picture,
  Plus,
  Promotion,
  ShoppingBag,
  Ticket,
} from "@element-plus/icons-vue";
import { useUserInfoStore } from "@/stores/userInfo";
import { advertisementUploadService } from "@/api/advertisement";
import { adSlotOrderFindUsable } from "@/api/adSlotOrder";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});
const ad = ref({
  title: "",
  filePath: "",
  uploaderId: 0,
  coverImg: "",
});
const adSlotOrderList = ref([]);
const adSlotCount = ref(0);
const uploading = ref(false);
const submitting = ref(false);

async function loadUsableSlots() {
  if (!user.value.userId) return;
  const result = await adSlotOrderFindUsable(user.value.userId);
  adSlotOrderList.value = Array.isArray(result?.data) ? result.data : [];
  adSlotCount.value = adSlotOrderList.value.length;
}

function beforeUpload() {
  uploading.value = true;
  return true;
}

function uploadAvatarSuccess(result) {
  uploading.value = false;
  if (result.code !== 0) {
    ElMessage.error(result.message || "封面上传失败");
    return;
  }
  ad.value.coverImg = result.data;
  ElMessage.success("广告封面上传成功");
}

function onUploadError() {
  uploading.value = false;
  ElMessage.error("封面上传失败，请稍后重试");
}

async function handleUpload() {
  if (adSlotCount.value === 0 || adSlotOrderList.value.length === 0) {
    ElMessage.error("您的已支付可用广告位不足，请先购买并完成支付");
    return;
  }
  if (!ad.value.title.trim() || !ad.value.filePath.trim() || !ad.value.coverImg) {
    ElMessage.warning("请上传封面并填写完整的广告标题和跳转网址");
    return;
  }

  submitting.value = true;
  try {
    const selectedOrder = adSlotOrderList.value[0];
    const res = await advertisementUploadService({
      title: ad.value.title.trim(),
      filePath: ad.value.filePath.trim(),
      coverImg: ad.value.coverImg,
      adSlotOrderId: selectedOrder?.adSlotOrderId,
    });
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "广告投放失败，请稍后重试");
      return;
    }
    await loadUsableSlots();
    ElMessage.success("广告已提交并扣减额度，等待平台管理员审核上线");
    ad.value.coverImg = "";
    ad.value.filePath = "";
    ad.value.title = "";
  } finally {
    submitting.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goAdvertiser() {
  router.push("/Advertiser");
}

function goPlacement() {
  router.push("/Placement");
}

function goMyAds() {
  router.push("/myAdvertisement");
}

onMounted(async () => {
  user.value = userInfoStore.info || {};
  ad.value.uploaderId = user.value.userId || 0;
  await loadUsableSlots();
});
</script>

<style scoped>
.ad-page,
.ad-page * {
  box-sizing: border-box;
}

.ad-page {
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
  max-width: 1180px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.quota-banner {
  border-radius: 16px;
  padding: 18px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.quota-banner.ready {
  background: #eef3ff;
  border: 1px solid #d5e0fa;
}

.quota-banner.warning {
  background: #fff5f6;
  border: 1px solid #f7cdd2;
}

.quota-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.quota-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: #fff;
  color: #254ecb;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.quota-banner.warning .quota-icon {
  color: #c93b4b;
}

.quota-icon svg {
  width: 22px;
  height: 22px;
}

.quota-title {
  font-size: 15px;
  font-weight: 650;
  color: #17223a;
}

.quota-title strong {
  font-size: 18px;
  color: #254ecb;
}

.quota-banner.warning .quota-title strong {
  color: #c93b4b;
}

.quota-desc {
  margin: 3px 0 0;
  font-size: 13px;
  color: #5b6b88;
}

.quota-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 9px 16px;
  border-radius: 10px;
  border: none;
  background: #315fea;
  color: #fff;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
}

.quota-btn svg {
  width: 15px;
  height: 15px;
}

.quota-btn:hover {
  background: #254ecb;
}

.placement-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 1fr);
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
  margin-bottom: 16px;
}

.field-head h2 {
  margin: 0;
  font-size: 16.5px;
  font-weight: 700;
}

.field-hint {
  font-size: 12.5px;
  color: #7c8aa5;
}

.cover-box {
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 12px;
  border: 1.5px dashed #cfd9eb;
  background: #f8faff;
  overflow: hidden;
  display: grid;
  place-items: center;
}

.cover-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.cover-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: #64748b;
  text-align: center;
  padding: 20px;
}

.empty-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #eaf0ff;
  color: #315fea;
  display: grid;
  place-items: center;
}

.empty-icon svg {
  width: 22px;
  height: 22px;
}

.cover-empty strong {
  font-size: 14px;
  color: #2c3a54;
}

.cover-empty span {
  font-size: 12.5px;
}

.upload-row {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.ok-text {
  font-size: 13px;
  font-weight: 600;
  color: #16794c;
}

.live-preview {
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid #eef2f8;
}

.preview-label {
  display: block;
  font-size: 12px;
  font-weight: 650;
  color: #6b7a99;
  margin-bottom: 10px;
}

.banner-preview {
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  border-radius: 12px;
  overflow: hidden;
  background: #0f1b33;
  color: #fff;
  min-height: 120px;
}

.banner-preview-media {
  position: relative;
  background: #172748;
}

.banner-preview-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.banner-preview-empty {
  height: 100%;
  display: grid;
  place-items: center;
  font-size: 12px;
  color: #93a7d1;
}

.banner-tag {
  position: absolute;
  top: 8px;
  left: 8px;
  font-size: 10px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 4px;
  background: rgba(12, 20, 38, 0.72);
}

.banner-preview-copy {
  padding: 14px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background: linear-gradient(125deg, #101e3b, #1d356b);
}

.banner-pill {
  align-self: flex-start;
  font-size: 10.5px;
  font-weight: 600;
  color: #bcd0ff;
  background: rgba(49, 95, 234, 0.3);
  padding: 2px 8px;
  border-radius: 999px;
}

.banner-preview-copy h4 {
  margin: 8px 0;
  font-size: 14px;
  line-height: 1.35;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.banner-cta {
  font-size: 11.5px;
  font-weight: 600;
  color: #9ab8ff;
}

.ad-form {
  display: flex;
  flex-direction: column;
  gap: 18px;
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

.text-input {
  width: 100%;
  padding: 11px 14px;
  border-radius: 10px;
  border: 1px solid #dce3ef;
  background: #f8faff;
  font: inherit;
  font-size: 14px;
  color: #17223a;
  outline: none;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.text-input:focus {
  background: #fff;
  border-color: #315fea;
}

.url-hint {
  font-size: 12px;
  color: #8b98b2;
}

.submit-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 8px;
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
}

.secondary-btn {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #4c5a73;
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

.primary-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

@media (max-width: 900px) {
  .placement-grid {
    grid-template-columns: 1fr;
  }
}
</style>
