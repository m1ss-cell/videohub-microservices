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
          <span class="nav-page-title">我的广告数据</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goAdvertiser">
            <ArrowLeft />
            <span>返回广告中心</span>
          </button>
          <button type="button" class="nav-btn primary" @click="goPlacements">
            <Promotion />
            <span>继续投放广告</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 顶部统计概览 -->
      <section class="kpi-grid">
        <div class="kpi-card">
          <span class="kpi-label">已投放广告总数</span>
          <strong class="kpi-value">{{ loading ? '--' : myAdvertisement.length }}</strong>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">累计可见曝光</span>
          <strong class="kpi-value accent">{{ loading ? '--' : totalImpressions }}</strong>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">累计点击 / CTR</span>
          <strong class="kpi-value">{{ loading ? '--' : `${totalClicks} (${overallCtr}%)` }}</strong>
        </div>
      </section>

      <!-- 广告列表 -->
      <section class="list-section">
        <div class="section-header">
          <div class="section-title-group">
            <h1>已投放广告列表</h1>
            <span v-if="!loading" class="count-pill">共 {{ myAdvertisement.length }} 条</span>
          </div>
        </div>

        <div v-if="loading" class="ads-grid">
          <div v-for="n in 3" :key="n" class="ad-card skeleton-card">
            <el-skeleton animated>
              <template #template>
                <el-skeleton-item variant="image" class="skeleton-thumb" />
                <div class="skeleton-body">
                  <el-skeleton-item variant="h3" style="width: 78%; height: 18px;" />
                  <el-skeleton-item variant="text" style="width: 50%; margin-top: 10px;" />
                </div>
              </template>
            </el-skeleton>
          </div>
        </div>

        <div v-else-if="myAdvertisement.length === 0" class="empty-card">
          <el-empty description="你还没有投放过任何广告">
            <el-button type="primary" @click="goPlacements">立即投放广告</el-button>
          </el-empty>
        </div>

        <div v-else class="ads-grid">
          <article
            v-for="ad in myAdvertisement"
            :key="ad.advertisementId"
            class="ad-card"
          >
            <div class="thumb-wrap">
              <img
                :src="ad.coverImg || defaultAvatar"
                :alt="ad.title || '广告封面'"
                class="thumb-img"
                loading="lazy"
                @error="onCoverError"
              />
              <span :class="['ad-badge', (ad.status || 'ACTIVE').toLowerCase()]">
                {{ statusLabel(ad.status) }}
              </span>
            </div>

            <div class="card-body">
              <h3 class="ad-title" :title="ad.title">{{ ad.title || '未命名广告' }}</h3>
              <p class="ad-window">
                有效期：{{ formatDate(ad.startTime) }} ~ {{ formatDate(ad.endTime) }}
              </p>

              <div class="metrics-strip">
                <span>曝光 <strong>{{ ad.impressionCount ?? 0 }}</strong></span>
                <span>点击 <strong>{{ ad.clickCount ?? ad.viewCount ?? 0 }}</strong></span>
                <span>UV <strong>{{ ad.uniqueVisitors ?? 0 }}</strong></span>
                <span>CTR <strong>{{ Number(ad.ctr || 0).toFixed(2) }}%</strong></span>
              </div>

              <div class="stats-row">
                <button
                  v-if="ad.status === 'ACTIVE' || ad.status === 'PAUSED'"
                  type="button"
                  class="visit-btn"
                  :disabled="busyId === ad.advertisementId"
                  @click="togglePause(ad)"
                >
                  <span>{{ ad.status === 'ACTIVE' ? '暂停投放' : '恢复上线' }}</span>
                </button>
                <button
                  type="button"
                  class="visit-btn primary-link"
                  @click="goAdReport(ad.advertisementId)"
                >
                  <span>详细报表</span>
                </button>
                <a
                  v-if="ad.filePath"
                  :href="ad.filePath"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="visit-btn"
                >
                  <span>落地页</span>
                  <TopRight />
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
  CaretRight,
  Promotion,
  TopRight,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { ElMessage } from "element-plus";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  advertisementGetByUserIdService,
  advertisementUpdateStatusService,
} from "@/api/advertisement";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const myAdvertisement = ref([]);
const loading = ref(true);
const busyId = ref(null);

const totalImpressions = computed(() =>
  myAdvertisement.value.reduce((sum, item) => sum + (Number(item.impressionCount) || 0), 0)
);

const totalClicks = computed(() =>
  myAdvertisement.value.reduce(
    (sum, item) => sum + (Number(item.clickCount ?? item.viewCount) || 0),
    0
  )
);

const overallCtr = computed(() => {
  if (totalImpressions.value <= 0) return "0.00";
  return ((totalClicks.value * 100) / totalImpressions.value).toFixed(2);
});

function formatDate(raw) {
  return raw ? String(raw).substring(0, 10) : "--";
}

function statusLabel(status) {
  const map = {
    PENDING: "待审核",
    ACTIVE: "投放中",
    PAUSED: "已暂停",
    EXPIRED: "已到期",
    REJECTED: "已驳回",
  };
  return map[status] || "投放中";
}

async function togglePause(ad) {
  const nextStatus = ad.status === "ACTIVE" ? "PAUSED" : "ACTIVE";
  busyId.value = ad.advertisementId;
  try {
    const res = await advertisementUpdateStatusService(ad.advertisementId, nextStatus);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "状态更新失败");
      return;
    }
    ad.status = res.data?.status || nextStatus;
    ElMessage.success(nextStatus === "PAUSED" ? "广告已暂停" : "广告已恢复上线");
  } finally {
    busyId.value = null;
  }
}

function goAdReport(advertisementId) {
  router.push({ path: "/Adanalysis", query: { advertisementId } });
}

function onCoverError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function goHome() {
  router.push("/home");
}

function goAdvertiser() {
  router.push("/Advertiser");
}

function goPlacements() {
  router.push("/Placements");
}

onMounted(async () => {
  const userId = userInfoStore.info?.userId;
  if (!userId) {
    loading.value = false;
    return;
  }
  try {
    const result = await advertisementGetByUserIdService(userId);
    myAdvertisement.value = Array.isArray(result?.data) ? result.data : [];
  } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
.ad-window {
  margin: 6px 0 10px;
  font-size: 12px;
  color: #7c8aa5;
}

.metrics-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  padding: 8px 10px;
  border-radius: 10px;
  background: #f6f8fd;
  border: 1px solid #e7edf7;
  font-size: 11.5px;
  color: #64748b;
  margin-bottom: 12px;
}

.metrics-strip strong {
  display: block;
  font-size: 13.5px;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.ad-badge.pending {
  background: rgba(217, 119, 6, 0.92) !important;
}

.ad-badge.paused {
  background: rgba(79, 70, 229, 0.9) !important;
}

.ad-badge.expired,
.ad-badge.rejected {
  background: rgba(185, 28, 28, 0.9) !important;
}

.visit-btn.primary-link {
  background: #eef3ff;
  border-color: #d5e0fa;
  color: #254ecb;
}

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
  max-width: 1200px;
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
  max-width: 1200px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  padding: 20px 22px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  box-shadow: 0 4px 14px rgba(23, 34, 58, 0.03);
}

.kpi-label {
  font-size: 13px;
  font-weight: 600;
  color: #6b7a99;
}

.kpi-value {
  font-size: 28px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.kpi-value.accent {
  color: #315fea;
}

.section-header {
  margin-bottom: 16px;
}

.section-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.section-title-group h1 {
  margin: 0;
  font-size: 20px;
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

.ads-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.ad-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.ad-card:hover {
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
}

.thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.ad-badge {
  position: absolute;
  top: 10px;
  left: 10px;
  font-size: 11px;
  font-weight: 700;
  color: #eaf8f0;
  background: rgba(22, 121, 76, 0.86);
  padding: 3px 9px;
  border-radius: 6px;
}

.card-body {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  flex: 1;
}

.ad-title {
  margin: 0;
  font-size: 15.5px;
  font-weight: 650;
  line-height: 1.45;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.9em;
}

.stats-row {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid #f0f3f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.stat-box {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stat-label {
  font-size: 11.5px;
  color: #7c8aa5;
}

.stat-val {
  font-size: 18px;
  font-weight: 750;
  color: #254ecb;
  font-variant-numeric: tabular-nums;
}

.visit-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 7px 12px;
  border-radius: 9px;
  border: 1px solid #d5e0fa;
  background: #eef3ff;
  color: #254ecb;
  font-size: 12.5px;
  font-weight: 600;
  text-decoration: none;
  transition: all 0.18s ease;
}

.visit-btn svg {
  width: 14px;
  height: 14px;
}

.visit-btn:hover {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.skeleton-card:hover {
  transform: none;
  box-shadow: none;
}

.skeleton-thumb {
  width: 100%;
  aspect-ratio: 16 / 9;
  height: auto;
}

.skeleton-body {
  padding: 16px;
}

.empty-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 40px 20px;
}

@media (max-width: 960px) {
  .ads-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .kpi-grid,
  .ads-grid {
    grid-template-columns: 1fr;
  }
}
</style>
