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
          <span class="nav-page-title">广告中心</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goHome">
            <ArrowLeft />
            <span>返回首页</span>
          </button>
          <button type="button" class="nav-btn" @click="goCooperation">
            <span>商业合作</span>
          </button>
          <button type="button" class="nav-btn primary" @click="goPlacements">
            <Promotion />
            <span>投放广告</span>
          </button>
          <button type="button" class="user-pill" @click="goProfile" title="个人中心">
            <img
              :src="user.avatar || defaultAvatar"
              alt="用户头像"
              class="user-avatar"
              @error="onAvatarError"
            />
            <span class="user-nickname">{{ user.nickname || '个人中心' }}</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 广告主欢迎横幅与核心指标 -->
      <section class="studio-hero">
        <div class="hero-copy">
          <span class="hero-tag">Advertiser Hub</span>
          <h1 class="hero-title">你好，{{ user.nickname || '广告主' }}</h1>
          <p class="hero-subtitle">
            在 VideoHub 首页精选轮播位精准触达观众，一站式管理广告位购买、物料投放与曝光数据。
          </p>
          <div class="hero-btns">
            <button type="button" class="hero-primary-btn" @click="goPlacements">
              <Promotion />
              <span>立即投放广告</span>
            </button>
            <button type="button" class="hero-ghost-btn" @click="goPlacement">
              <ShoppingBag />
              <span>购买广告位</span>
            </button>
          </div>
        </div>

        <div class="kpi-grid">
          <div class="kpi-card">
            <div class="kpi-icon blue">
              <Ticket />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">可用广告位</span>
              <strong class="kpi-value">{{ loading ? '--' : usableSlotCount }}</strong>
            </div>
          </div>

          <div class="kpi-card">
            <div class="kpi-icon indigo">
              <Promotion />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">已投放广告</span>
              <strong class="kpi-value">{{ loading ? '--' : myAds.length }}</strong>
            </div>
          </div>

          <div class="kpi-card">
            <div class="kpi-icon teal">
              <View />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">累计曝光/点击</span>
              <strong class="kpi-value">{{ loading ? '--' : totalViews }}</strong>
            </div>
          </div>
        </div>
      </section>

      <!-- 三大核心入口 -->
      <section class="feature-section">
        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">投放工作台</h2>
            <span class="section-badge">核心功能</span>
          </div>
        </div>

        <div class="feature-grid">
          <button type="button" class="feature-card" @click="goPlacement">
            <span class="feature-icon blue">
              <ShoppingBag />
            </span>
            <div class="feature-body">
              <h3>广告位购买</h3>
              <p>灵活选择 1 天至 365 天广告位租期，即时结算并充入可用广告位额度。</p>
            </div>
            <span class="feature-link">
              <span>前往购买</span>
              <ArrowRight />
            </span>
          </button>

          <button type="button" class="feature-card" @click="goPlacements">
            <span class="feature-icon indigo">
              <Promotion />
            </span>
            <div class="feature-body">
              <h3>投放广告</h3>
              <p>上传广告封面、设置标题与跳转落地页，即刻参与首页 3 条轮播推广展示。</p>
            </div>
            <span class="feature-link">
              <span>创建投放</span>
              <ArrowRight />
            </span>
          </button>

          <button type="button" class="feature-card" @click="goMyAds">
            <span class="feature-icon teal">
              <DataAnalysis />
            </span>
            <div class="feature-body">
              <h3>数据分析</h3>
              <p>查看所有已投放广告的点击量与落地页表现，评估推广转化效果。</p>
            </div>
            <span class="feature-link">
              <span>查看我的广告</span>
              <ArrowRight />
            </span>
          </button>

          <button type="button" class="feature-card" @click="goCooperation">
            <span class="feature-icon blue">
              <Promotion />
            </span>
            <div class="feature-body">
              <h3>商业合作平台</h3>
              <p>检索平台真实创作者数据，发起商单与授权合作邀约并自动发送站内私信通知。</p>
            </div>
            <span class="feature-link">
              <span>发起创作者合作</span>
              <ArrowRight />
            </span>
          </button>
        </div>
      </section>

      <!-- 已投放广告预览 -->
      <section class="ads-preview-section">
        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">最近投放的广告</h2>
            <span v-if="!loading" class="section-badge">共 {{ myAds.length }} 条</span>
          </div>
          <button v-if="myAds.length > 0" type="button" class="ghost-btn" @click="goMyAds">
            <span>查看全部数据</span>
            <ArrowRight />
          </button>
        </div>

        <div v-if="loading" class="ads-grid">
          <div v-for="n in 3" :key="n" class="ad-card skeleton-card">
            <el-skeleton animated>
              <template #template>
                <el-skeleton-item variant="image" class="skeleton-thumb" />
                <div class="skeleton-body">
                  <el-skeleton-item variant="h3" style="width: 78%; height: 18px;" />
                  <el-skeleton-item variant="text" style="width: 45%; margin-top: 10px;" />
                </div>
              </template>
            </el-skeleton>
          </div>
        </div>

        <div v-else-if="myAds.length === 0" class="empty-card">
          <el-empty description="你还没有投放过广告，购买广告位后即可开始投放">
            <el-button type="primary" @click="goPlacement">去购买广告位</el-button>
          </el-empty>
        </div>

        <div v-else class="ads-grid">
          <article v-for="ad in myAds.slice(0, 6)" :key="ad.advertisementId" class="ad-card">
            <div class="ad-thumb-wrap">
              <img
                :src="ad.coverImg || defaultAvatar"
                :alt="ad.title"
                class="ad-thumb"
                loading="lazy"
                @error="onAvatarError"
              />
              <span class="ad-tag">广告</span>
            </div>
            <div class="ad-body">
              <h3 class="ad-title" :title="ad.title">{{ ad.title || '未命名广告' }}</h3>
              <div class="ad-footer">
                <span class="ad-views">
                  <View />
                  <span>{{ ad.viewCount ?? 0 }} 次点击</span>
                </span>
                <a
                  v-if="ad.filePath"
                  :href="ad.filePath"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="ad-url-link"
                >
                  访问落地页
                </a>
              </div>
            </div>
          </article>
        </div>
      </section>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import {
  ArrowLeft,
  ArrowRight,
  CaretRight,
  DataAnalysis,
  Promotion,
  ShoppingBag,
  Ticket,
  View,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import { adSlotOrderFindUsable } from "@/api/adSlotOrder";
import { advertisementGetByUserIdService } from "@/api/advertisement";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});
const usableSlotCount = ref(0);
const myAds = ref([]);
const loading = ref(true);

const totalViews = computed(() =>
  myAds.value.reduce((sum, item) => sum + (Number(item.viewCount) || 0), 0)
);

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function goHome() {
  router.push("/home");
}

function goProfile() {
  router.push("/PersonalInformation");
}

function goPlacement() {
  router.push("/Placement");
}

function goPlacements() {
  router.push("/Placements");
}

function goMyAds() {
  router.push("/myAdvertisement");
}

function goCooperation() {
  router.push("/Cooperation");
}

onMounted(async () => {
  user.value = userInfoStore.info || {};
  const userId = user.value.userId;
  if (!userId) {
    loading.value = false;
    return;
  }
  try {
    const [slotRes, adsRes] = await Promise.allSettled([
      adSlotOrderFindUsable(userId),
      advertisementGetByUserIdService(userId),
    ]);
    if (slotRes.status === "fulfilled" && Array.isArray(slotRes.value?.data)) {
      usableSlotCount.value = slotRes.value.data.length;
    }
    if (adsRes.status === "fulfilled" && Array.isArray(adsRes.value?.data)) {
      myAds.value = adsRes.value.data;
    }
  } finally {
    loading.value = false;
  }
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
  max-width: 1260px;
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

.user-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
}

.user-nickname {
  font-size: 13px;
  font-weight: 600;
  max-width: 90px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.main-content {
  max-width: 1260px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 30px;
}

.studio-hero {
  border-radius: 20px;
  padding: 30px 32px;
  color: #f7faff;
  background:
    radial-gradient(circle at 14% 20%, rgba(101, 145, 255, 0.35), transparent 46%),
    radial-gradient(circle at 86% 80%, rgba(49, 95, 234, 0.42), transparent 50%),
    linear-gradient(125deg, #0f1b33 0%, #1c3468 58%, #264893 100%);
  box-shadow: 0 14px 34px rgba(15, 27, 51, 0.16);
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
  gap: 28px;
  align-items: center;
}

.hero-tag {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: #bcd0ff;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.18);
  padding: 4px 10px;
  border-radius: 999px;
}

.hero-title {
  margin: 12px 0 8px;
  font-size: 28px;
  font-weight: 750;
  color: #fff;
}

.hero-subtitle {
  margin: 0;
  font-size: 14.5px;
  line-height: 1.6;
  color: rgba(226, 235, 252, 0.86);
}

.hero-btns {
  margin-top: 20px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-primary-btn,
.hero-ghost-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 10px 20px;
  border-radius: 11px;
  font-size: 14px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.2s ease;
}

.hero-primary-btn svg,
.hero-ghost-btn svg {
  width: 16px;
  height: 16px;
}

.hero-primary-btn {
  border: none;
  background: #fff;
  color: #1f45b8;
}

.hero-primary-btn:hover {
  background: #eef3ff;
  transform: translateY(-1px);
}

.hero-ghost-btn {
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.hero-ghost-btn:hover {
  background: rgba(255, 255, 255, 0.18);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  padding: 16px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.kpi-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: grid;
  place-items: center;
}

.kpi-icon svg {
  width: 19px;
  height: 19px;
}

.kpi-icon.blue {
  background: rgba(96, 165, 250, 0.24);
  color: #bfdbfe;
}

.kpi-icon.indigo {
  background: rgba(165, 180, 252, 0.24);
  color: #e0e7ff;
}

.kpi-icon.teal {
  background: rgba(94, 234, 212, 0.22);
  color: #99f6e4;
}

.kpi-label {
  display: block;
  font-size: 12.5px;
  color: rgba(226, 235, 252, 0.8);
}

.kpi-value {
  font-size: 24px;
  font-weight: 750;
  color: #fff;
  font-variant-numeric: tabular-nums;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 16px;
}

.section-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.section-title {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
}

.section-badge {
  font-size: 12px;
  font-weight: 600;
  color: #4c5a73;
  background: #e9eef7;
  padding: 4px 10px;
  border-radius: 999px;
}

.ghost-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #3f4f6b;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 999px;
  cursor: pointer;
}

.ghost-btn svg {
  width: 14px;
  height: 14px;
}

.ghost-btn:hover {
  color: #254ecb;
  border-color: #b8c9f9;
  background: #f5f8ff;
}

.feature-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
}

.ads-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

@media (max-width: 1080px) {
  .feature-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.feature-card {
  width: 100%;
  text-align: left;
  padding: 24px;
  border-radius: 16px;
  border: 1px solid #e4eaf4;
  background: #fff;
  display: flex;
  flex-direction: column;
  gap: 16px;
  cursor: pointer;
  box-shadow: 0 4px 16px rgba(23, 34, 58, 0.04);
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.feature-card:hover {
  transform: translateY(-4px);
  border-color: #bfd1fb;
  box-shadow: 0 14px 28px rgba(23, 34, 58, 0.08);
}

.feature-icon {
  width: 48px;
  height: 48px;
  border-radius: 13px;
  display: grid;
  place-items: center;
}

.feature-icon svg {
  width: 24px;
  height: 24px;
}

.feature-icon.blue {
  background: #eaf0ff;
  color: #254ecb;
}

.feature-icon.indigo {
  background: #efeafe;
  color: #5b3df5;
}

.feature-icon.teal {
  background: #e6f7f4;
  color: #0e8a74;
}

.feature-body h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
}

.feature-body p {
  margin: 8px 0 0;
  font-size: 13.5px;
  line-height: 1.6;
  color: #64748b;
}

.feature-link {
  margin-top: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13.5px;
  font-weight: 650;
  color: #315fea;
}

.feature-link svg {
  width: 15px;
  height: 15px;
}

.ad-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.ad-thumb-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #17223a;
  overflow: hidden;
}

.ad-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.ad-tag {
  position: absolute;
  top: 10px;
  left: 10px;
  font-size: 11px;
  font-weight: 700;
  color: #e2ebff;
  background: rgba(12, 20, 38, 0.72);
  padding: 3px 8px;
  border-radius: 6px;
}

.ad-body {
  padding: 14px 16px 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  flex: 1;
}

.ad-title {
  margin: 0;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.ad-footer {
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px solid #f0f3f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
}

.ad-views {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #5b6b88;
  font-weight: 600;
}

.ad-views svg {
  width: 14px;
  height: 14px;
}

.ad-url-link {
  color: #315fea;
  font-weight: 600;
  text-decoration: none;
}

.ad-url-link:hover {
  text-decoration: underline;
}

.skeleton-thumb {
  width: 100%;
  aspect-ratio: 16 / 9;
  height: auto;
}

.skeleton-body {
  padding: 14px 16px;
}

.empty-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 36px 20px;
}

@media (max-width: 1024px) {
  .studio-hero {
    grid-template-columns: 1fr;
  }

  .feature-grid,
  .ads-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .kpi-grid,
  .feature-grid,
  .ads-grid {
    grid-template-columns: 1fr;
  }

  .user-nickname {
    display: none;
  }
}
</style>
