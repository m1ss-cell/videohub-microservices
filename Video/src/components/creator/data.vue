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
          <span class="nav-page-title">创作数据中心</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goMyVideos">
            <VideoCamera />
            <span>作品管理</span>
          </button>
          <button type="button" class="nav-btn" @click="goCreatHome">
            <ArrowLeft />
            <span>返回创作中心</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 顶部控制条：视图切换 + 作品选择 + 时间范围 -->
      <section class="control-bar panel-card">
        <div class="control-left">
          <div class="mode-tabs" role="tablist" aria-label="数据分析维度">
            <button
              type="button"
              role="tab"
              :aria-selected="activeMode === 'overview'"
              :class="['mode-tab', { active: activeMode === 'overview' }]"
              @click="switchToOverview"
            >
              <DataAnalysis />
              <span>频道总览</span>
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="activeMode === 'video'"
              :class="['mode-tab', { active: activeMode === 'video' }]"
              :disabled="creatorVideos.length === 0 && !selectedVideoId"
              @click="switchToVideoTab"
            >
              <TrendCharts />
              <span>单作品深度分析</span>
            </button>
          </div>

          <div v-if="activeMode === 'video' && creatorVideos.length > 0" class="video-switcher">
            <el-select
              v-model="selectedVideoId"
              filterable
              placeholder="切换要分析的视频作品"
              size="default"
              style="width: 280px"
              @change="onSelectVideoChange"
            >
              <el-option
                v-for="item in creatorVideos"
                :key="item.videoId"
                :label="item.title || `视频 #${item.videoId}`"
                :value="item.videoId"
              />
            </el-select>
          </div>
        </div>

        <div class="range-group" role="group" aria-label="统计周期">
          <button
            v-for="opt in rangeOptions"
            :key="opt.value"
            type="button"
            :class="['range-btn', { active: selectedRange === opt.value }]"
            @click="changeRange(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
      </section>

      <!-- 单作品上下文卡片 -->
      <section v-if="activeMode === 'video'" class="panel-card video-context-card">
        <div class="context-left">
          <img
            :src="currentVideo.coverImg || defaultAvatar"
            :alt="currentVideo.title || '视频封面'"
            class="context-thumb"
            @error="onCoverError"
          />
          <div class="context-info">
            <div class="context-badges">
              <span class="context-badge">单作品多维诊断</span>
              <span v-if="summary.peakDate" class="peak-badge">
                峰值日 {{ summary.peakDate }}（{{ formatNumber(summary.peakDayViews) }} 播放）
              </span>
            </div>
            <h1 class="context-title">
              {{ currentVideo.title || `视频 #${selectedVideoId || '--'}` }}
            </h1>
            <p class="context-date">
              <span v-if="currentVideo.uploadTime">发布于 {{ formatDate(currentVideo.uploadTime) }}</span>
              <span v-if="dateWindowLabel"> · 统计区间 {{ dateWindowLabel }}</span>
            </p>
          </div>
        </div>

        <div class="context-actions">
          <button type="button" class="nav-btn" @click="previewVideo(selectedVideoId)">
            <VideoPlay />
            <span>播放视频</span>
          </button>
          <button type="button" class="nav-btn primary-soft" @click="goComments(selectedVideoId)">
            <ChatLineRound />
            <span>管理评论</span>
          </button>
        </div>
      </section>

      <!-- 频道总览欢迎条 -->
      <section v-else class="overview-banner">
        <div class="banner-copy">
          <span class="banner-tag">CHANNEL ANALYTICS</span>
          <h1>创作者数据总览</h1>
          <p>
            汇总你名下 <strong>{{ summary.videoCount ?? creatorVideos.length }}</strong> 个视频作品的播放、完播、互动与流量结构
            <span v-if="dateWindowLabel">（{{ dateWindowLabel }}）</span>
          </p>
        </div>
        <div class="banner-meta">
          <div class="banner-stat">
            <span class="banner-stat-label">当前总粉丝</span>
            <strong class="banner-stat-val">{{ formatNumber(summary.followerCount) }}</strong>
          </div>
          <div class="banner-divider"></div>
          <div class="banner-stat">
            <span class="banner-stat-label">本期新增粉丝</span>
            <strong class="banner-stat-val accent">+{{ formatNumber(summary.newFollowers) }}</strong>
          </div>
        </div>
      </section>

      <!-- 加载骨架 -->
      <section v-if="loading" class="kpi-grid">
        <div v-for="n in 6" :key="n" class="kpi-card">
          <el-skeleton :rows="2" animated />
        </div>
      </section>

      <!-- 核心指标卡（6 维 KPI + 环比） -->
      <section v-else class="kpi-grid">
        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">总播放量</span>
            <span :class="['growth-pill', growthClass(summary.viewsGrowthPct)]">
              {{ formatGrowth(summary.viewsGrowthPct) }}
            </span>
          </div>
          <strong class="kpi-value accent">{{ formatNumber(summary.totalViews) }}</strong>
          <span class="kpi-sub">独立观众 {{ formatNumber(summary.uniqueViewers) }} 人</span>
        </article>

        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">完播率 / 均播时长</span>
            <span class="meta-chip">观看质量</span>
          </div>
          <strong class="kpi-value">{{ formatPercent(summary.completionRate) }}</strong>
          <span class="kpi-sub">平均观看 {{ formatDuration(summary.avgWatchDurationSec) }}</span>
        </article>

        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">获赞总数</span>
            <span :class="['growth-pill', growthClass(summary.likesGrowthPct)]">
              {{ formatGrowth(summary.likesGrowthPct) }}
            </span>
          </div>
          <strong class="kpi-value">{{ formatNumber(summary.totalLikes) }}</strong>
          <span class="kpi-sub">
            点赞率 {{ formatPercent(computedLikeRate) }}
          </span>
        </article>

        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">收藏总数</span>
            <span :class="['growth-pill', growthClass(summary.favoritesGrowthPct)]">
              {{ formatGrowth(summary.favoritesGrowthPct) }}
            </span>
          </div>
          <strong class="kpi-value">{{ formatNumber(summary.totalFavorites) }}</strong>
          <span class="kpi-sub">
            收藏率 {{ formatPercent(computedFavoriteRate) }}
          </span>
        </article>

        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">评论 · 弹幕 · 分享</span>
            <span :class="['growth-pill', growthClass(summary.interactionsGrowthPct)]">
              {{ formatGrowth(summary.interactionsGrowthPct) }}
            </span>
          </div>
          <strong class="kpi-value">{{ formatNumber(totalDiscussionCount) }}</strong>
          <span class="kpi-sub">
            评 {{ formatNumber(summary.totalComments) }} · 弹 {{ formatNumber(summary.totalDanmaku) }} · 转 {{ formatNumber(summary.totalShares) }}
          </span>
        </article>

        <article class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">综合互动率</span>
            <span :class="['growth-pill', growthClass(summary.followersGrowthPct)]">
              涨粉 {{ formatGrowth(summary.followersGrowthPct) }}
            </span>
          </div>
          <strong class="kpi-value teal">{{ formatPercent(summary.engagementRate) }}</strong>
          <span class="kpi-sub">本期带来新粉 +{{ formatNumber(summary.newFollowers) }}</span>
        </article>
      </section>

      <!-- 主趋势图卡片（多指标切换） -->
      <section class="panel-card chart-card">
        <div class="card-header">
          <div>
            <h2>{{ trendChartTitle }}</h2>
            <p>支持切换播放、互动、讨论维度，对比同周期各项指标走势</p>
          </div>
          <div class="metric-tabs" role="group" aria-label="趋势指标切换">
            <button
              v-for="tab in trendTabs"
              :key="tab.key"
              type="button"
              :class="['metric-tab', { active: activeTrendTab === tab.key }]"
              @click="switchTrendTab(tab.key)"
            >
              {{ tab.label }}
            </button>
          </div>
        </div>

        <div ref="trendChartRef" class="chart-box-lg"></div>
      </section>

      <!-- 频道总览模式：流量来源 + 互动构成 + 作品排行榜 -->
      <template v-if="activeMode === 'overview'">
        <section class="two-col-grid">
          <div class="panel-card">
            <div class="card-header compact">
              <div>
                <h2>流量来源分布</h2>
                <p>观众通过哪些入口发现并观看你的视频</p>
              </div>
              <span class="metric-pill">渠道分析</span>
            </div>
            <div v-if="trafficSources.length === 0" class="chart-empty">
              <el-empty description="暂无真实流量来源记录，待观众访问视频后自动统计" :image-size="64" />
            </div>
            <div v-else ref="trafficChartRef" class="chart-box-md"></div>
          </div>

          <div class="panel-card">
            <div class="card-header compact">
              <div>
                <h2>互动行为构成</h2>
                <p>本周期内观众点赞、收藏、弹幕、评论与分享分布</p>
              </div>
              <span class="metric-pill">互动漏斗</span>
            </div>
            <div ref="engagementChartRef" class="chart-box-md"></div>
          </div>
        </section>

        <!-- 作品表现排行榜 -->
        <section class="panel-card">
          <div class="card-header">
            <div>
              <h2>作品表现排行榜</h2>
              <p>点击列头或切换排序维度，快速定位高转化爆款与待优化视频</p>
            </div>
            <div class="sort-controls">
              <span class="sort-label">排序：</span>
              <button
                v-for="opt in sortOptions"
                :key="opt.key"
                type="button"
                :class="['sort-pill', { active: sortBy === opt.key }]"
                @click="sortBy = opt.key"
              >
                {{ opt.label }}
              </button>
            </div>
          </div>

          <div v-if="sortedTopVideos.length === 0" class="empty-wrap">
            <el-empty description="暂无视频数据，发布第一个作品后即可查看排行" />
          </div>

          <div v-else class="table-scroll">
            <table class="perf-table">
              <thead>
                <tr>
                  <th class="col-rank">#</th>
                  <th class="col-video">视频作品</th>
                  <th class="num">播放量</th>
                  <th class="num">点赞</th>
                  <th class="num">收藏</th>
                  <th class="num">评论/弹幕</th>
                  <th class="num">完播率</th>
                  <th class="num">均播时长</th>
                  <th class="num">互动率</th>
                  <th class="col-act">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(row, idx) in sortedTopVideos" :key="row.videoId">
                  <td class="col-rank">
                    <span :class="['rank-badge', idx < 3 ? `top-${idx + 1}` : '']">
                      {{ idx + 1 }}
                    </span>
                  </td>
                  <td class="col-video">
                    <div class="video-cell" @click="drillIntoVideo(row.videoId)">
                      <img
                        :src="row.coverImg || defaultAvatar"
                        :alt="row.title"
                        class="mini-thumb"
                        @error="onCoverError"
                      />
                      <div class="video-cell-meta">
                        <span class="video-cell-title" :title="row.title">
                          {{ row.title || `视频 #${row.videoId}` }}
                        </span>
                        <span class="video-cell-date">发布于 {{ formatDate(row.uploadTime) }}</span>
                      </div>
                    </div>
                  </td>
                  <td class="num strong">{{ formatNumber(row.viewCount) }}</td>
                  <td class="num">{{ formatNumber(row.likeCount) }}</td>
                  <td class="num">{{ formatNumber(row.favoriteCount) }}</td>
                  <td class="num">
                    {{ formatNumber(row.commentCount) }} / {{ formatNumber(row.danmakuCount) }}
                  </td>
                  <td class="num">
                    <span class="rate-tag">{{ formatPercent(row.completionRate) }}</span>
                  </td>
                  <td class="num">{{ formatDuration(row.avgWatchDurationSec) }}</td>
                  <td class="num accent-text">{{ formatPercent(row.engagementRate) }}</td>
                  <td class="col-act">
                    <button
                      type="button"
                      class="table-btn"
                      @click="drillIntoVideo(row.videoId)"
                    >
                      深度分析
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </template>

      <!-- 单作品深度分析模式：留存曲线 + 五维雷达 + 流量来源 + 智能诊断 + 月度明细 -->
      <template v-else>
        <section class="two-col-grid">
          <div class="panel-card">
            <div class="card-header compact">
              <div>
                <h2>观众留存曲线</h2>
                <p>从 0% 到 100% 播放进度的观众留存比例变化</p>
              </div>
              <span class="metric-pill">完播 {{ formatPercent(summary.completionRate) }}</span>
            </div>
            <div v-if="retentionCurve.length === 0" class="chart-empty">
              <el-empty description="暂无真实播放进度记录，待观众播放视频后自动采集留存曲线" :image-size="64" />
            </div>
            <div v-else ref="retentionChartRef" class="chart-box-md"></div>
          </div>

          <div class="panel-card">
            <div class="card-header compact">
              <div>
                <h2>内容质量五维评估</h2>
                <p>本作品综合表现与你的频道平均水平对比</p>
              </div>
              <span class="metric-pill">本作品 vs 均值</span>
            </div>
            <div ref="radarChartRef" class="chart-box-md"></div>
          </div>
        </section>

        <section class="two-col-grid">
          <div class="panel-card">
            <div class="card-header compact">
              <div>
                <h2>单作品流量来源</h2>
                <p>该视频在各推荐与发现渠道的播放贡献</p>
              </div>
              <span class="metric-pill">渠道拆解</span>
            </div>
            <div v-if="trafficSources.length === 0" class="chart-empty">
              <el-empty description="暂无真实流量来源记录，待观众访问该视频后自动统计" :image-size="64" />
            </div>
            <div v-else ref="trafficChartRef" class="chart-box-md"></div>
          </div>

          <div class="panel-card insights-card">
            <div class="card-header compact">
              <div>
                <h2>智能数据诊断与优化建议</h2>
                <p>基于完播率、互动转化与流量结构自动生成的创作建议</p>
              </div>
              <span class="metric-pill">创作参谋</span>
            </div>

            <div class="insights-list">
              <div
                v-for="(item, idx) in insights"
                :key="idx"
                :class="['insight-item', item.level || 'tip']"
              >
                <div class="insight-dot"></div>
                <div class="insight-body">
                  <h3>{{ item.title }}</h3>
                  <p>{{ item.detail }}</p>
                </div>
              </div>
            </div>
          </div>
        </section>

        <!-- 近 6 个月播放量明细条 -->
        <section v-if="monthlyViews.length > 0" class="panel-card">
          <div class="card-header compact">
            <div>
              <h2>近 6 个月自然月播放明细</h2>
              <p>按自然月统计该视频的长期长尾播放表现</p>
            </div>
            <span class="metric-pill">月度长尾</span>
          </div>

          <div class="month-breakdown">
            <div
              v-for="m in monthlyViews"
              :key="m.month"
              class="month-cell"
            >
              <span class="month-name">{{ m.month }}</span>
              <strong class="month-val">{{ formatNumber(m.views) }}</strong>
            </div>
          </div>
        </section>
      </template>
    </main>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import * as echarts from "echarts";
import {
  ArrowLeft,
  CaretRight,
  ChatLineRound,
  DataAnalysis,
  TrendCharts,
  VideoCamera,
  VideoPlay,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import { videoGetByUserIdService } from "@/api/video";
import {
  getCreatorOverviewService,
  getVideoAnalyticsDetailService,
} from "@/api/analytics";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const rangeOptions = [
  { label: "近 7 天", value: "7d" },
  { label: "近 30 天", value: "30d" },
  { label: "近 90 天", value: "90d" },
  { label: "近 6 个月", value: "180d" },
  { label: "全部时间", value: "all" },
];

const trendTabs = [
  { key: "views", label: "播放趋势" },
  { key: "interactions", label: "点赞与收藏" },
  { key: "discussions", label: "评论 · 弹幕 · 涨粉" },
];

const sortOptions = [
  { key: "viewCount", label: "播放量" },
  { key: "likeCount", label: "点赞" },
  { key: "favoriteCount", label: "收藏" },
  { key: "completionRate", label: "完播率" },
  { key: "engagementRate", label: "互动率" },
];

const activeMode = ref("overview"); // 'overview' | 'video'
const selectedRange = ref("30d");
const activeTrendTab = ref("views");
const sortBy = ref("viewCount");
const loading = ref(true);

const creatorVideos = ref([]);
const selectedVideoId = ref(null);

const dateWindow = ref({ startDate: "", endDate: "" });
const summary = ref({});
const dailyTrend = ref([]);
const trafficSources = ref([]);
const topVideos = ref([]);

// Single video specific
const currentVideo = ref({});
const monthlyViews = ref([]);
const retentionCurve = ref([]);
const engagementRadar = ref(null);
const insights = ref([]);

// Chart DOM refs & ECharts instances
const trendChartRef = ref(null);
const trafficChartRef = ref(null);
const engagementChartRef = ref(null);
const retentionChartRef = ref(null);
const radarChartRef = ref(null);

let trendChart = null;
let trafficChart = null;
let engagementChart = null;
let retentionChart = null;
let radarChart = null;

const dateWindowLabel = computed(() => {
  if (!dateWindow.value.startDate || !dateWindow.value.endDate) return "";
  return `${dateWindow.value.startDate} ~ ${dateWindow.value.endDate}`;
});

const trendChartTitle = computed(() => {
  const prefix = activeMode.value === "overview" ? "频道整体" : "单作品";
  const labelMap = {
    views: "播放量与独立观众趋势",
    interactions: "点赞、收藏与分享趋势",
    discussions: "评论、弹幕与新增粉丝趋势",
  };
  return `${prefix}${labelMap[activeTrendTab.value] || "趋势"}`;
});

const totalDiscussionCount = computed(() => {
  const s = summary.value || {};
  return (
    (Number(s.totalComments) || 0) +
    (Number(s.totalDanmaku) || 0) +
    (Number(s.totalShares) || 0)
  );
});

const computedLikeRate = computed(() => {
  const s = summary.value || {};
  if (s.likeRate != null) return s.likeRate;
  const views = Number(s.totalViews) || 0;
  return views > 0 ? ((Number(s.totalLikes) || 0) * 100) / views : 0;
});

const computedFavoriteRate = computed(() => {
  const s = summary.value || {};
  if (s.favoriteRate != null) return s.favoriteRate;
  const views = Number(s.totalViews) || 0;
  return views > 0 ? ((Number(s.totalFavorites) || 0) * 100) / views : 0;
});

const sortedTopVideos = computed(() => {
  const key = sortBy.value;
  return [...topVideos.value].sort(
    (a, b) => (Number(b[key]) || 0) - (Number(a[key]) || 0)
  );
});

function formatNumber(val) {
  const n = Number(val);
  if (!Number.isFinite(n)) return "0";
  return n.toLocaleString("zh-CN");
}

function formatPercent(val) {
  const n = Number(val);
  if (!Number.isFinite(n)) return "0.0%";
  return `${n.toFixed(1)}%`;
}

function formatDuration(sec) {
  const n = Math.round(Number(sec) || 0);
  const mins = Math.floor(n / 60);
  const rem = n % 60;
  return `${mins}分${String(rem).padStart(2, "0")}秒`;
}

function formatGrowth(val) {
  const n = Number(val);
  if (!Number.isFinite(n)) return "0.0%";
  if (n > 0) return `↑ +${n.toFixed(1)}%`;
  if (n < 0) return `↓ ${n.toFixed(1)}%`;
  return "0.0%";
}

function growthClass(val) {
  const n = Number(val);
  if (!Number.isFinite(n) || n === 0) return "flat";
  return n > 0 ? "up" : "down";
}

function formatDate(rawTime) {
  if (!rawTime) return "";
  return String(rawTime).substring(0, 10);
}

function onCoverError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function disposeAllCharts() {
  [trendChart, trafficChart, engagementChart, retentionChart, radarChart].forEach((c) => {
    if (c) c.dispose();
  });
  trendChart = null;
  trafficChart = null;
  engagementChart = null;
  retentionChart = null;
  radarChart = null;
}

function resizeAllCharts() {
  [trendChart, trafficChart, engagementChart, retentionChart, radarChart].forEach((c) => {
    if (c) c.resize();
  });
}

function renderTrendChart() {
  if (!trendChartRef.value) return;
  if (trendChart) trendChart.dispose();
  trendChart = echarts.init(trendChartRef.value);

  const dates = dailyTrend.value.map((d) =>
    d.statDate ? String(d.statDate).slice(5) : ""
  );

  let series = [];
  if (activeTrendTab.value === "views") {
    series = [
      {
        name: "播放量",
        type: "line",
        smooth: 0.35,
        showSymbol: dates.length <= 31,
        symbolSize: 6,
        data: dailyTrend.value.map((d) => Number(d.viewCount) || 0),
        itemStyle: { color: "#315fea" },
        lineStyle: { width: 3, color: "#315fea" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(49, 95, 234, 0.28)" },
            { offset: 1, color: "rgba(49, 95, 234, 0.01)" },
          ]),
        },
      },
      {
        name: "独立观众",
        type: "line",
        smooth: 0.35,
        showSymbol: false,
        data: dailyTrend.value.map((d) => Number(d.uniqueViewers) || 0),
        itemStyle: { color: "#14b8a6" },
        lineStyle: { width: 2.2, type: "dashed", color: "#14b8a6" },
      },
    ];
  } else if (activeTrendTab.value === "interactions") {
    series = [
      {
        name: "点赞数",
        type: "line",
        smooth: 0.35,
        showSymbol: dates.length <= 31,
        data: dailyTrend.value.map((d) => Number(d.likeCount) || 0),
        itemStyle: { color: "#f43f5e" },
        lineStyle: { width: 2.8, color: "#f43f5e" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(244, 63, 94, 0.22)" },
            { offset: 1, color: "rgba(244, 63, 94, 0.01)" },
          ]),
        },
      },
      {
        name: "收藏数",
        type: "line",
        smooth: 0.35,
        showSymbol: false,
        data: dailyTrend.value.map((d) => Number(d.favoriteCount) || 0),
        itemStyle: { color: "#f59e0b" },
        lineStyle: { width: 2.4, color: "#f59e0b" },
      },
      {
        name: "分享数",
        type: "bar",
        barMaxWidth: 12,
        data: dailyTrend.value.map((d) => Number(d.shareCount) || 0),
        itemStyle: { color: "rgba(99, 102, 241, 0.45)", borderRadius: [4, 4, 0, 0] },
      },
    ];
  } else {
    series = [
      {
        name: "弹幕数",
        type: "line",
        smooth: 0.35,
        showSymbol: false,
        data: dailyTrend.value.map((d) => Number(d.danmakuCount) || 0),
        itemStyle: { color: "#6366f1" },
        lineStyle: { width: 2.6, color: "#6366f1" },
      },
      {
        name: "评论数",
        type: "line",
        smooth: 0.35,
        showSymbol: false,
        data: dailyTrend.value.map((d) => Number(d.commentCount) || 0),
        itemStyle: { color: "#0ea5e9" },
        lineStyle: { width: 2.4, color: "#0ea5e9" },
      },
      {
        name: "新增粉丝",
        type: "bar",
        barMaxWidth: 12,
        data: dailyTrend.value.map((d) => Number(d.newFollowers) || 0),
        itemStyle: { color: "rgba(20, 184, 166, 0.55)", borderRadius: [4, 4, 0, 0] },
      },
    ];
  }

  trendChart.setOption({
    tooltip: {
      trigger: "axis",
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12.5 },
    },
    legend: {
      top: 0,
      right: 6,
      icon: "circle",
      itemWidth: 9,
      itemHeight: 9,
      textStyle: { color: "#5b6b88", fontSize: 12.5 },
    },
    grid: { left: 48, right: 20, top: 38, bottom: 28 },
    xAxis: {
      type: "category",
      data: dates,
      boundaryGap: activeTrendTab.value !== "views",
      axisLine: { lineStyle: { color: "#e2e8f0" } },
      axisLabel: { color: "#64748b", fontSize: 11.5 },
    },
    yAxis: {
      type: "value",
      splitLine: { lineStyle: { color: "#eef2f8", type: "dashed" } },
      axisLabel: { color: "#64748b", fontSize: 11.5 },
    },
    series,
  });
}

function renderTrafficChart() {
  if (!trafficChartRef.value || trafficSources.value.length === 0) {
    if (trafficChart) {
      trafficChart.dispose();
      trafficChart = null;
    }
    return;
  }
  if (trafficChart) trafficChart.dispose();
  trafficChart = echarts.init(trafficChartRef.value);

  const colors = ["#315fea", "#14b8a6", "#6366f1", "#f59e0b", "#ec4899"];
  const data = (trafficSources.value || []).map((s, i) => ({
    name: s.sourceName,
    value: Number(s.viewCount) || 0,
    itemStyle: { color: colors[i % colors.length] },
  }));

  trafficChart.setOption({
    tooltip: {
      trigger: "item",
      formatter: "{b}<br/>播放量：{c}（{d}%）",
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12.5 },
    },
    legend: {
      orient: "vertical",
      right: 10,
      top: "middle",
      itemWidth: 10,
      itemHeight: 10,
      icon: "circle",
      textStyle: { color: "#475569", fontSize: 12.5 },
    },
    series: [
      {
        name: "流量来源",
        type: "pie",
        radius: ["48%", "74%"],
        center: ["36%", "50%"],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: "#fff", borderWidth: 2 },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: 13, fontWeight: "bold" },
        },
        data,
      },
    ],
  });
}

function renderEngagementChart() {
  if (!engagementChartRef.value) return;
  if (engagementChart) engagementChart.dispose();
  engagementChart = echarts.init(engagementChartRef.value);

  const s = summary.value || {};
  const labels = ["点赞", "收藏", "弹幕", "分享", "评论"];
  const values = [
    Number(s.totalLikes) || 0,
    Number(s.totalFavorites) || 0,
    Number(s.totalDanmaku) || 0,
    Number(s.totalShares) || 0,
    Number(s.totalComments) || 0,
  ];
  const barColors = ["#f43f5e", "#f59e0b", "#6366f1", "#14b8a6", "#315fea"];

  engagementChart.setOption({
    tooltip: {
      trigger: "axis",
      axisPointer: { type: "shadow" },
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12.5 },
    },
    grid: { left: 54, right: 32, top: 14, bottom: 24 },
    xAxis: {
      type: "value",
      splitLine: { lineStyle: { color: "#eef2f8", type: "dashed" } },
      axisLabel: { color: "#64748b", fontSize: 11.5 },
    },
    yAxis: {
      type: "category",
      inverse: true,
      data: labels,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: "#334155", fontSize: 12.5, fontWeight: 600 },
    },
    series: [
      {
        type: "bar",
        barWidth: 20,
        data: values.map((v, i) => ({
          value: v,
          itemStyle: { color: barColors[i], borderRadius: [0, 8, 8, 0] },
        })),
        label: {
          show: true,
          position: "right",
          color: "#475569",
          fontSize: 12,
          fontWeight: 600,
        },
      },
    ],
  });
}

function renderRetentionChart() {
  if (!retentionChartRef.value || retentionCurve.value.length === 0) {
    if (retentionChart) {
      retentionChart.dispose();
      retentionChart = null;
    }
    return;
  }
  if (retentionChart) retentionChart.dispose();
  retentionChart = echarts.init(retentionChartRef.value);

  const labels = (retentionCurve.value || []).map((p) => `${p.progressPct}%`);
  const values = (retentionCurve.value || []).map((p) => Number(p.retentionRate) || 0);

  retentionChart.setOption({
    tooltip: {
      trigger: "axis",
      formatter: "播放进度 {b}<br/>观众留存率：<b>{c}%</b>",
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12.5 },
    },
    grid: { left: 46, right: 20, top: 20, bottom: 28 },
    xAxis: {
      type: "category",
      data: labels,
      boundaryGap: false,
      axisLine: { lineStyle: { color: "#e2e8f0" } },
      axisLabel: { color: "#64748b", fontSize: 11.5 },
    },
    yAxis: {
      type: "value",
      min: 0,
      max: 100,
      axisLabel: { color: "#64748b", fontSize: 11.5, formatter: "{value}%" },
      splitLine: { lineStyle: { color: "#eef2f8", type: "dashed" } },
    },
    series: [
      {
        name: "留存率",
        type: "line",
        smooth: 0.35,
        symbolSize: 6,
        data: values,
        itemStyle: { color: "#14b8a6" },
        lineStyle: { width: 3, color: "#14b8a6" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(20, 184, 166, 0.32)" },
            { offset: 1, color: "rgba(20, 184, 166, 0.02)" },
          ]),
        },
      },
    ],
  });
}

function renderRadarChart() {
  if (!radarChartRef.value || !engagementRadar.value) return;
  if (radarChart) radarChart.dispose();
  radarChart = echarts.init(radarChartRef.value);

  const indicators = (engagementRadar.value.indicators || []).map((name) => ({
    name,
    max: 100,
  }));

  radarChart.setOption({
    tooltip: {
      trigger: "item",
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12 },
    },
    legend: {
      bottom: 0,
      itemWidth: 10,
      itemHeight: 10,
      textStyle: { color: "#475569", fontSize: 12 },
    },
    radar: {
      center: ["50%", "46%"],
      radius: "66%",
      indicator: indicators,
      axisName: { color: "#475569", fontSize: 12, fontWeight: 600 },
      splitArea: { areaStyle: { color: ["#f8faff", "#ffffff"] } },
      splitLine: { lineStyle: { color: "#e2e8f0" } },
    },
    series: [
      {
        type: "radar",
        data: [
          {
            value: engagementRadar.value.videoScores || [],
            name: "本作品表现",
            symbolSize: 5,
            itemStyle: { color: "#315fea" },
            lineStyle: { width: 2.5, color: "#315fea" },
            areaStyle: { color: "rgba(49, 95, 234, 0.22)" },
          },
          {
            value: engagementRadar.value.creatorAvgScores || [],
            name: "频道平均水平",
            symbolSize: 4,
            itemStyle: { color: "#94a3b8" },
            lineStyle: { width: 2, type: "dashed", color: "#94a3b8" },
            areaStyle: { color: "rgba(148, 163, 184, 0.12)" },
          },
        ],
      },
    ],
  });
}

async function renderVisibleCharts() {
  await nextTick();
  renderTrendChart();
  renderTrafficChart();
  if (activeMode.value === "overview") {
    renderEngagementChart();
  } else {
    renderRetentionChart();
    renderRadarChart();
  }
}

async function loadAnalyticsData() {
  const userId = userInfoStore.info?.userId;
  loading.value = true;
  try {
    if (activeMode.value === "video" && selectedVideoId.value) {
      const res = await getVideoAnalyticsDetailService(
        selectedVideoId.value,
        selectedRange.value
      );
      const data = res?.data || {};
      dateWindow.value = {
        startDate: data.startDate || "",
        endDate: data.endDate || "",
      };
      currentVideo.value = data.video || {};
      summary.value = data.summary || {};
      dailyTrend.value = Array.isArray(data.dailyTrend) ? data.dailyTrend : [];
      monthlyViews.value = Array.isArray(data.monthlyViews) ? data.monthlyViews : [];
      trafficSources.value = Array.isArray(data.trafficSources) ? data.trafficSources : [];
      retentionCurve.value = Array.isArray(data.retentionCurve) ? data.retentionCurve : [];
      engagementRadar.value = data.engagementRadar || null;
      insights.value = Array.isArray(data.insights) ? data.insights : [];
    } else if (userId) {
      const res = await getCreatorOverviewService(userId, selectedRange.value);
      const data = res?.data || {};
      dateWindow.value = {
        startDate: data.startDate || "",
        endDate: data.endDate || "",
      };
      summary.value = data.summary || {};
      dailyTrend.value = Array.isArray(data.dailyTrend) ? data.dailyTrend : [];
      trafficSources.value = Array.isArray(data.trafficSources) ? data.trafficSources : [];
      topVideos.value = Array.isArray(data.topVideos) ? data.topVideos : [];
      if (topVideos.value.length > 0 && !selectedVideoId.value) {
        selectedVideoId.value = topVideos.value[0].videoId;
      }
    }
  } finally {
    loading.value = false;
    await renderVisibleCharts();
  }
}

function switchToOverview() {
  if (activeMode.value === "overview") return;
  activeMode.value = "overview";
  router.replace({ path: "/data" });
  loadAnalyticsData();
}

function switchToVideoTab() {
  if (!selectedVideoId.value && creatorVideos.value.length > 0) {
    selectedVideoId.value = creatorVideos.value[0].videoId;
  }
  if (!selectedVideoId.value) return;
  activeMode.value = "video";
  router.replace({ path: "/data", query: { videoId: selectedVideoId.value } });
  loadAnalyticsData();
}

function drillIntoVideo(videoId) {
  selectedVideoId.value = Number(videoId);
  activeMode.value = "video";
  router.replace({ path: "/data", query: { videoId: selectedVideoId.value } });
  loadAnalyticsData();
}

function onSelectVideoChange(newId) {
  if (!newId) return;
  router.replace({ path: "/data", query: { videoId: newId } });
  loadAnalyticsData();
}

function changeRange(val) {
  if (selectedRange.value === val) return;
  selectedRange.value = val;
  loadAnalyticsData();
}

function switchTrendTab(key) {
  activeTrendTab.value = key;
  renderTrendChart();
}

function goHome() {
  router.push("/home");
}

function goCreatHome() {
  router.push("/CreatHome");
}

function goMyVideos() {
  router.push({ path: "/myVideo", query: { flag: 0 } });
}

function goComments(videoId) {
  router.push({ path: "/comment", query: { videoId } });
}

function previewVideo(videoId) {
  if (!videoId) return;
  window.open(`/Videopage?videoId=${videoId}&source=${encodeURIComponent("个人主页")}`, "_blank");
}

watch(
  () => route.query.videoId,
  (val) => {
    const parsed = Number(val);
    if (parsed > 0) {
      if (selectedVideoId.value !== parsed || activeMode.value !== "video") {
        selectedVideoId.value = parsed;
        activeMode.value = "video";
        loadAnalyticsData();
      }
    }
  }
);

onMounted(async () => {
  window.addEventListener("resize", resizeAllCharts);
  const userId = userInfoStore.info?.userId;
  if (userId) {
    try {
      const listRes = await videoGetByUserIdService(userId);
      creatorVideos.value = Array.isArray(listRes?.data) ? listRes.data : [];
    } catch (e) {
      creatorVideos.value = [];
    }
  }

  const qVideoId = Number(route.query.videoId);
  if (qVideoId > 0) {
    selectedVideoId.value = qVideoId;
    activeMode.value = "video";
  } else {
    activeMode.value = "overview";
    if (creatorVideos.value.length > 0) {
      selectedVideoId.value = creatorVideos.value[0].videoId;
    }
  }

  await loadAnalyticsData();
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", resizeAllCharts);
  disposeAllCharts();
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
  max-width: 1240px;
  margin: 0 auto;
  padding: 24px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 20px 24px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
}

/* 顶部控制条 */
.control-bar {
  padding: 14px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.control-left {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.mode-tabs {
  display: inline-flex;
  padding: 4px;
  border-radius: 12px;
  background: #edf1f8;
  border: 1px solid #dde4f0;
}

.mode-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  color: #52627f;
  font-size: 13.5px;
  font-weight: 650;
  padding: 7px 14px;
  border-radius: 9px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.mode-tab svg {
  width: 15px;
  height: 15px;
}

.mode-tab.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 2px 6px rgba(23, 34, 58, 0.08);
}

.mode-tab:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.range-group {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #f1f5fb;
  border: 1px solid #e2e8f4;
  gap: 2px;
}

.range-btn {
  border: none;
  background: transparent;
  color: #5b6b88;
  font-size: 12.5px;
  font-weight: 600;
  padding: 6px 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.range-btn.active {
  background: #315fea;
  color: #fff;
}

/* 总览横幅 */
.overview-banner {
  border-radius: 18px;
  padding: 24px 28px;
  color: #f7faff;
  background:
    radial-gradient(circle at 12% 20%, rgba(101, 145, 255, 0.32), transparent 46%),
    radial-gradient(circle at 88% 80%, rgba(20, 184, 166, 0.25), transparent 52%),
    linear-gradient(125deg, #0f1b33 0%, #1c3468 58%, #264893 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.banner-tag {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: #bcd0ff;
  background: rgba(255, 255, 255, 0.12);
  padding: 3px 10px;
  border-radius: 999px;
}

.banner-copy h1 {
  margin: 8px 0 4px;
  font-size: 24px;
  font-weight: 750;
}

.banner-copy p {
  margin: 0;
  font-size: 13.5px;
  color: rgba(226, 235, 252, 0.86);
}

.banner-meta {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 14px 22px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
}

.banner-stat {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.banner-stat-label {
  font-size: 12px;
  color: rgba(226, 235, 252, 0.8);
}

.banner-stat-val {
  font-size: 22px;
  font-weight: 750;
  font-variant-numeric: tabular-nums;
}

.banner-stat-val.accent {
  color: #5eead4;
}

.banner-divider {
  width: 1px;
  height: 34px;
  background: rgba(255, 255, 255, 0.2);
}

/* 单作品上下文卡片 */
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
  width: 136px;
  aspect-ratio: 16 / 9;
  border-radius: 10px;
  object-fit: cover;
  background: #17223a;
  flex-shrink: 0;
}

.context-info {
  min-width: 0;
}

.context-badges {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.context-badge {
  font-size: 11.5px;
  font-weight: 650;
  color: #254ecb;
  background: #eef3ff;
  padding: 3px 9px;
  border-radius: 999px;
}

.peak-badge {
  font-size: 11.5px;
  font-weight: 600;
  color: #0f766e;
  background: #e6fffa;
  padding: 3px 9px;
  border-radius: 999px;
}

.context-title {
  margin: 6px 0 4px;
  font-size: 18px;
  font-weight: 750;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.context-date {
  margin: 0;
  font-size: 13px;
  color: #7c8aa5;
}

.context-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* 6 KPI 卡片 */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  padding: 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  box-shadow: 0 4px 14px rgba(23, 34, 58, 0.03);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.kpi-label {
  font-size: 13px;
  color: #64748b;
  font-weight: 600;
}

.growth-pill {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  font-variant-numeric: tabular-nums;
}

.growth-pill.up {
  color: #0f766e;
  background: #e6fffa;
}

.growth-pill.down {
  color: #be123c;
  background: #fff1f2;
}

.growth-pill.flat {
  color: #64748b;
  background: #f1f5f9;
}

.meta-chip {
  font-size: 11px;
  font-weight: 650;
  color: #4f46e5;
  background: #eef2ff;
  padding: 2px 8px;
  border-radius: 999px;
}

.kpi-value {
  font-size: 26px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
}

.kpi-value.accent {
  color: #315fea;
}

.kpi-value.teal {
  color: #0d9488;
}

.kpi-sub {
  font-size: 12px;
  color: #7c8aa5;
}

/* 图表头与容器 */
.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.card-header.compact {
  margin-bottom: 12px;
}

.card-header h2 {
  margin: 0;
  font-size: 16.5px;
  font-weight: 700;
}

.card-header p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #7c8aa5;
}

.metric-pill {
  font-size: 12px;
  font-weight: 650;
  color: #254ecb;
  background: #eef3ff;
  border: 1px solid #d5e0fa;
  padding: 4px 11px;
  border-radius: 999px;
  white-space: nowrap;
}

.metric-tabs {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #f1f5fb;
  border: 1px solid #e2e8f4;
  gap: 2px;
}

.metric-tab {
  border: none;
  background: transparent;
  color: #5b6b88;
  font-size: 12.5px;
  font-weight: 600;
  padding: 5px 11px;
  border-radius: 7px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.metric-tab.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.chart-box-lg {
  width: 100%;
  height: 330px;
}

.chart-box-md {
  width: 100%;
  height: 270px;
}

.chart-empty {
  height: 270px;
  display: grid;
  place-items: center;
}

.two-col-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

/* 作品排行榜表格 */
.sort-controls {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.sort-label {
  font-size: 12.5px;
  color: #64748b;
}

.sort-pill {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #475569;
  font-size: 12px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.sort-pill.active {
  border-color: #315fea;
  background: #eef3ff;
  color: #254ecb;
}

.table-scroll {
  overflow-x: auto;
}

.perf-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.perf-table th {
  text-align: left;
  padding: 10px 12px;
  color: #64748b;
  font-weight: 650;
  font-size: 12px;
  border-bottom: 1px solid #e6ecf5;
  white-space: nowrap;
}

.perf-table td {
  padding: 12px;
  border-bottom: 1px solid #f1f5fb;
  vertical-align: middle;
  white-space: nowrap;
}

.perf-table tbody tr:hover {
  background: #f8faff;
}

.perf-table .num {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.perf-table .strong {
  font-weight: 700;
  color: #17223a;
}

.perf-table .accent-text {
  font-weight: 700;
  color: #0d9488;
}

.col-rank {
  width: 44px;
}

.rank-badge {
  display: inline-grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 750;
  background: #eef2f8;
  color: #64748b;
}

.rank-badge.top-1 {
  background: #fef3c7;
  color: #b45309;
}

.rank-badge.top-2 {
  background: #e2e8f0;
  color: #334155;
}

.rank-badge.top-3 {
  background: #ffedd5;
  color: #c2410c;
}

.video-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  max-width: 300px;
}

.mini-thumb {
  width: 64px;
  aspect-ratio: 16 / 9;
  border-radius: 6px;
  object-fit: cover;
  background: #17223a;
  flex-shrink: 0;
}

.video-cell-meta {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.video-cell-title {
  font-weight: 650;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.video-cell:hover .video-cell-title {
  color: #254ecb;
}

.video-cell-date {
  font-size: 11.5px;
  color: #8a97b1;
}

.rate-tag {
  display: inline-block;
  padding: 2px 7px;
  border-radius: 6px;
  background: #eef3ff;
  color: #254ecb;
  font-weight: 650;
  font-size: 12px;
}

.table-btn {
  border: 1px solid #d5e0fa;
  background: #eef3ff;
  color: #254ecb;
  font-size: 12px;
  font-weight: 650;
  padding: 5px 11px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.table-btn:hover {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

/* 智能诊断 */
.insights-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.insight-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 13px 15px;
  border-radius: 12px;
  border: 1px solid #e7edf7;
  background: #f9fbff;
}

.insight-item.positive {
  background: #f0fdfa;
  border-color: #ccfbf1;
}

.insight-item.warning {
  background: #fffbeb;
  border-color: #fef3c7;
}

.insight-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 5px;
  flex-shrink: 0;
  background: #315fea;
}

.insight-item.positive .insight-dot {
  background: #14b8a6;
}

.insight-item.warning .insight-dot {
  background: #f59e0b;
}

.insight-body h3 {
  margin: 0 0 4px;
  font-size: 14px;
  font-weight: 700;
  color: #17223a;
}

.insight-body p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.55;
  color: #475569;
}

/* 月度明细 */
.month-breakdown {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.month-cell {
  background: #f8faff;
  border: 1px solid #e9eef7;
  border-radius: 10px;
  padding: 12px;
  text-align: center;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.month-name {
  font-size: 12px;
  color: #7c8aa5;
}

.month-val {
  font-size: 17px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.empty-wrap {
  padding: 20px 0;
}

@media (max-width: 980px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .two-col-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .kpi-grid {
    grid-template-columns: 1fr;
  }

  .month-breakdown {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
