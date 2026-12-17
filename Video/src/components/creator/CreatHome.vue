<template>
  <div class="creator-page">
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
          <span class="nav-page-title">创作中心</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goHome">
            <ArrowLeft />
            <span>返回首页</span>
          </button>
          <button type="button" class="nav-btn" @click="goMessages">
            <ChatDotRound />
            <span>消息</span>
          </button>
          <button type="button" class="nav-btn" @click="goCooperation">
            <span>商业合作</span>
          </button>
          <button type="button" class="nav-btn primary" @click="toUpload">
            <UploadFilled />
            <span>发布视频</span>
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
      <!-- 创作者欢迎横幅与核心指标 -->
      <section class="studio-hero">
        <div class="hero-copy">
          <span class="hero-tag">Creator Studio</span>
          <h1 class="hero-title">你好，{{ user.nickname || '创作者' }}</h1>
          <p class="hero-subtitle">
            在这里发布你的视频作品、追踪播放数据趋势，并与观众实时互动。
          </p>
          <div class="hero-btns">
            <button type="button" class="hero-primary-btn" @click="toUpload">
              <UploadFilled />
              <span>立即上传视频</span>
            </button>
            <button type="button" class="hero-ghost-btn" @click="toData">
              <DataAnalysis />
              <span>查看数据分析</span>
            </button>
          </div>
        </div>

        <div class="kpi-grid">
          <div class="kpi-card">
            <div class="kpi-icon blue">
              <VideoCamera />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">已发布作品</span>
              <strong class="kpi-value">{{ loading ? '--' : myVideos.length }}</strong>
            </div>
          </div>

          <div class="kpi-card">
            <div class="kpi-icon indigo">
              <User />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">粉丝总数</span>
              <strong class="kpi-value">{{ loading ? '--' : followerCount }}</strong>
            </div>
          </div>

          <div class="kpi-card">
            <div class="kpi-icon teal">
              <View />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">近 30 天播放</span>
              <strong class="kpi-value">{{ loading ? '--' : formatNumber(totalViews) }}</strong>
            </div>
          </div>

          <div class="kpi-card">
            <div class="kpi-icon rose">
              <DataAnalysis />
            </div>
            <div class="kpi-meta">
              <span class="kpi-label">综合互动率</span>
              <strong class="kpi-value">{{ loading ? '--' : `${engagementRate.toFixed(1)}%` }}</strong>
            </div>
          </div>
        </div>
      </section>

      <!-- 核心功能入口 -->
      <section class="feature-section" aria-label="创作功能入口">
        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">创作工作台</h2>
            <span class="section-badge">核心功能</span>
          </div>
        </div>

        <div class="feature-grid">
          <button type="button" class="feature-card" @click="toUpload">
            <span class="feature-icon blue">
              <UploadFilled />
            </span>
            <div class="feature-body">
              <h3>上传视频</h3>
              <p>上传本地视频与精选封面，填写标题与简介并发布到首页推荐流。</p>
            </div>
            <span class="feature-link">
              <span>前往发布</span>
              <ArrowRight />
            </span>
          </button>

          <button type="button" class="feature-card" @click="toData">
            <span class="feature-icon indigo">
              <DataAnalysis />
            </span>
            <div class="feature-body">
              <h3>数据分析</h3>
              <p>多维洞察频道总览与单作品表现：播放、完播率、留存曲线、点赞收藏与流量来源。</p>
            </div>
            <span class="feature-link">
              <span>进入数据中心</span>
              <ArrowRight />
            </span>
          </button>

          <button type="button" class="feature-card" @click="toComment">
            <span class="feature-icon teal">
              <ChatLineRound />
            </span>
            <div class="feature-body">
              <h3>回复评论</h3>
              <p>集中浏览观众在各作品下的留言与讨论，及时回复提升粉丝黏性。</p>
            </div>
            <span class="feature-link">
              <span>管理互动</span>
              <ArrowRight />
            </span>
          </button>
        </div>
      </section>

      <!-- 我的作品快捷管理 -->
      <section class="works-section" aria-label="我的作品">
        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">我的作品</h2>
            <span v-if="!loading" class="section-badge">共 {{ myVideos.length }} 个视频</span>
          </div>
          <button v-if="myVideos.length > 0" type="button" class="ghost-btn" @click="toManageVideos">
            <span>全部作品管理</span>
            <ArrowRight />
          </button>
        </div>

        <div v-if="loading" class="works-grid">
          <div v-for="n in 3" :key="n" class="work-card skeleton-card">
            <el-skeleton animated>
              <template #template>
                <el-skeleton-item variant="image" class="skeleton-thumb" />
                <div class="skeleton-body">
                  <el-skeleton-item variant="h3" style="width: 82%; height: 18px;" />
                  <el-skeleton-item variant="text" style="width: 48%; margin-top: 10px;" />
                </div>
              </template>
            </el-skeleton>
          </div>
        </div>

        <div v-else-if="myVideos.length === 0" class="empty-card">
          <el-empty description="你还没有发布过视频作品，快上传第一个作品吧">
            <el-button type="primary" @click="toUpload">立即上传视频</el-button>
          </el-empty>
        </div>

        <div v-else class="works-grid">
          <article
            v-for="video in sortedVideos"
            :key="video.videoId"
            class="work-card"
          >
            <div class="work-thumb-wrap" @click="previewVideo(video.videoId)" title="点击预览播放">
              <img
                :src="video.coverImg || defaultAvatar"
                :alt="video.title || '视频封面'"
                class="work-thumb"
                loading="lazy"
                @error="onCoverError"
              />
              <div class="work-overlay" aria-hidden="true">
                <span class="play-badge">
                  <CaretRight />
                </span>
              </div>
              <span v-if="video.formattedDate" class="date-chip">
                <Clock />
                <span>{{ video.formattedDate }}</span>
              </span>
            </div>

            <div class="work-body">
              <h3
                class="work-title"
                :title="video.title"
                @click="previewVideo(video.videoId)"
              >
                {{ video.title || '未命名视频' }}
              </h3>

              <div v-if="video.stats" class="work-stats">
                <span>播放 {{ formatNumber(video.stats.viewCount) }}</span>
                <span>·</span>
                <span>点赞 {{ formatNumber(video.stats.likeCount) }}</span>
                <span>·</span>
                <span>完播 {{ Number(video.stats.completionRate || 0).toFixed(1) }}%</span>
              </div>

              <div class="work-actions">
                <button
                  type="button"
                  class="work-btn"
                  @click="goVideoData(video.videoId)"
                >
                  <DataAnalysis />
                  <span>看数据</span>
                </button>
                <button
                  type="button"
                  class="work-btn"
                  @click="goVideoComments(video.videoId)"
                >
                  <ChatLineRound />
                  <span>回评论</span>
                </button>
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
  ChatDotRound,
  ChatLineRound,
  Clock,
  DataAnalysis,
  UploadFilled,
  User,
  VideoCamera,
  View,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import { videoGetByUserIdService } from "@/api/video";
import { followerGetService } from "@/api/follow";
import { getCreatorOverviewService } from "@/api/analytics";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});
const myVideos = ref([]);
const followerCount = ref(0);
const totalViews = ref(0);
const engagementRate = ref(0);
const loading = ref(true);

function formatNumber(val) {
  const n = Number(val);
  return Number.isFinite(n) ? n.toLocaleString("zh-CN") : "0";
}

function formatDate(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime);
  return str.length >= 10 ? str.substring(0, 10) : str;
}

function parseTimestamp(rawTime) {
  if (!rawTime) return 0;
  const ts = Date.parse(String(rawTime).replace(" ", "T"));
  return Number.isNaN(ts) ? 0 : ts;
}

const sortedVideos = computed(() =>
  [...myVideos.value].sort(
    (a, b) => parseTimestamp(b.uploadTime) - parseTimestamp(a.uploadTime)
  )
);

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function onCoverError(event) {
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

function goMessages() {
  window.open("/im", "_blank");
}

function goCooperation() {
  router.push("/Cooperation");
}

function toUpload() {
  router.push("/upload");
}

function toData() {
  router.push("/data");
}

function toManageVideos() {
  router.push({ path: "/myVideo", query: { flag: 0 } });
}

function toComment() {
  router.push({ path: "/myVideo", query: { flag: 1 } });
}

function goVideoData(videoId) {
  if (!videoId) return;
  router.push({ path: "/data", query: { videoId } });
}

function goVideoComments(videoId) {
  if (!videoId) return;
  router.push({ path: "/comment", query: { videoId } });
}

function previewVideo(videoId) {
  if (!videoId) return;
  window.open(`/Videopage?videoId=${videoId}&source=${encodeURIComponent("个人主页")}`, "_blank");
}

async function loadStudioData(userId) {
  loading.value = true;
  try {
    const [videosRes, followersRes, overviewRes] = await Promise.allSettled([
      videoGetByUserIdService(userId),
      followerGetService(userId),
      getCreatorOverviewService(userId, "30d"),
    ]);

    const overviewData =
      overviewRes.status === "fulfilled" && overviewRes.value?.data
        ? overviewRes.value.data
        : null;
    const statsByVideoId = new Map();
    if (Array.isArray(overviewData?.topVideos)) {
      for (const row of overviewData.topVideos) {
        statsByVideoId.set(row.videoId, row);
      }
    }

    const rawVideos =
      videosRes.status === "fulfilled" && Array.isArray(videosRes.value?.data)
        ? videosRes.value.data
        : [];
    myVideos.value = rawVideos.map((v) => ({
      ...v,
      formattedDate: formatDate(v.uploadTime),
      stats: statsByVideoId.get(v.videoId) || null,
    }));

    followerCount.value =
      followersRes.status === "fulfilled" && Array.isArray(followersRes.value?.data)
        ? followersRes.value.data.length
        : 0;

    totalViews.value = Number(overviewData?.summary?.totalViews) || 0;
    engagementRate.value = Number(overviewData?.summary?.engagementRate) || 0;
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  user.value = userInfoStore.info || {};
  if (user.value.userId) {
    loadStudioData(user.value.userId);
  } else {
    loading.value = false;
  }
});
</script>

<style scoped>
.creator-page,
.creator-page * {
  box-sizing: border-box;
}

.creator-page {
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

.nav-btn.primary {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.nav-btn.primary:hover {
  background: #254ecb;
  border-color: #254ecb;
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
  transition: all 0.18s ease;
}

.user-pill:hover {
  border-color: #b8c9f9;
  box-shadow: 0 2px 8px rgba(23, 34, 58, 0.06);
}

.user-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e5ebf5;
}

.user-nickname {
  font-size: 13px;
  font-weight: 600;
  color: #17223a;
  max-width: 88px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 主体容器 */
.main-content {
  max-width: 1260px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 30px;
}

/* 欢迎横幅与 KPI */
.studio-hero {
  border-radius: 20px;
  padding: 30px 32px;
  color: #f7faff;
  background:
    radial-gradient(circle at 12% 20%, rgba(101, 145, 255, 0.35), transparent 46%),
    radial-gradient(circle at 88% 80%, rgba(49, 95, 234, 0.42), transparent 50%),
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
  letter-spacing: -0.02em;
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
  box-shadow: 0 6px 16px rgba(8, 17, 40, 0.18);
}

.hero-primary-btn:hover {
  background: #eef3ff;
  transform: translateY(-1px);
}

.hero-ghost-btn {
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
  backdrop-filter: blur(6px);
}

.hero-ghost-btn:hover {
  background: rgba(255, 255, 255, 0.18);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.kpi-card {
  padding: 16px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(8px);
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

.kpi-icon.rose {
  background: rgba(251, 113, 133, 0.24);
  color: #fecdd3;
}

.work-stats {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-size: 12px;
  color: #6b7a99;
  font-variant-numeric: tabular-nums;
}

.kpi-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.kpi-label {
  font-size: 12.5px;
  color: rgba(226, 235, 252, 0.8);
}

.kpi-value {
  font-size: 24px;
  font-weight: 750;
  color: #fff;
  font-variant-numeric: tabular-nums;
}

/* 通用分节标题 */
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 16px;
  flex-wrap: wrap;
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
  color: #17223a;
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
  transition: all 0.18s ease;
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

/* 三大核心功能卡片 */
.feature-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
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
  color: #17223a;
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
  transition: transform 0.2s ease;
}

.feature-card:hover .feature-link svg {
  transform: translateX(4px);
}

/* 我的作品列表 */
.works-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.work-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.work-card:hover {
  transform: translateY(-3px);
  border-color: #c2d2fa;
  box-shadow: 0 12px 24px rgba(23, 34, 58, 0.08);
}

.work-thumb-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #17223a;
  overflow: hidden;
  cursor: pointer;
}

.work-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.35s ease;
}

.work-card:hover .work-thumb {
  transform: scale(1.05);
}

.work-overlay {
  position: absolute;
  inset: 0;
  background: rgba(12, 20, 38, 0.38);
  display: grid;
  place-items: center;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.work-thumb-wrap:hover .work-overlay {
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
  font-weight: 500;
}

.date-chip svg {
  width: 12px;
  height: 12px;
}

.work-body {
  padding: 14px 16px 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  flex: 1;
}

.work-title {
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

.work-title:hover {
  color: #254ecb;
}

.work-actions {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid #f0f3f9;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.work-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 10px;
  border-radius: 8px;
  border: 1px solid #e2e8f4;
  background: #f8faff;
  color: #3f4f6b;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.work-btn svg {
  width: 14px;
  height: 14px;
}

.work-btn:hover {
  background: #eef3ff;
  border-color: #bfd1fb;
  color: #254ecb;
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
  padding: 36px 20px;
}

/* 响应式 */
@media (max-width: 1024px) {
  .studio-hero {
    grid-template-columns: 1fr;
  }

  .feature-grid,
  .works-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .nav-inner {
    padding: 10px 16px;
  }

  .main-content {
    padding: 18px 16px 42px;
  }

  .studio-hero {
    padding: 22px 20px;
  }

  .kpi-grid,
  .feature-grid,
  .works-grid {
    grid-template-columns: 1fr;
  }

  .user-nickname {
    display: none;
  }
}
</style>
