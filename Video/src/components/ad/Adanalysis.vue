<template>
  <div class="ad-page">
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
          <span class="nav-page-title">广告数据分析</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goMyAds">
            <DataAnalysis />
            <span>我的广告列表</span>
          </button>
          <button type="button" class="nav-btn" @click="goAdvertiser">
            <ArrowLeft />
            <span>返回广告中心</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 控制条 -->
      <section class="panel-card control-bar">
        <div class="control-left">
          <el-select
            v-model="selectedAdId"
            placeholder="全部广告汇总"
            clearable
            style="width: 280px"
            @change="loadAnalytics"
          >
            <el-option :value="null" label="全部广告汇总" />
            <el-option
              v-for="item in adsList"
              :key="item.advertisementId"
              :label="`${item.title || '广告 #' + item.advertisementId}（${statusLabel(item.status)}）`"
              :value="item.advertisementId"
            />
          </el-select>
          <span v-if="dateRangeText" class="date-range-text">{{ dateRangeText }}</span>
        </div>

        <div class="range-group">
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

      <!-- 4 维真实 KPI 卡 -->
      <section class="kpi-grid">
        <article class="kpi-card">
          <span class="kpi-label">可见曝光量</span>
          <strong class="kpi-value accent">{{ formatNum(summary.impressions) }}</strong>
          <span class="kpi-sub">首页轮播实际展示次数</span>
        </article>
        <article class="kpi-card">
          <span class="kpi-label">广告点击量</span>
          <strong class="kpi-value">{{ formatNum(summary.clicks) }}</strong>
          <span class="kpi-sub">用户点击跳转落地页次数</span>
        </article>
        <article class="kpi-card">
          <span class="kpi-label">去重访客数 (UV)</span>
          <strong class="kpi-value">{{ formatNum(summary.uniqueVisitors) }}</strong>
          <span class="kpi-sub">按日去重独立触达人数</span>
        </article>
        <article class="kpi-card">
          <span class="kpi-label">点击率 (CTR)</span>
          <strong class="kpi-value teal">{{ Number(summary.ctr || 0).toFixed(2) }}%</strong>
          <span class="kpi-sub">点击量 ÷ 可见曝光量</span>
        </article>
      </section>

      <!-- ECharts 真实趋势图 -->
      <section class="panel-card">
        <div class="card-header">
          <div>
            <h2>曝光、点击与去重访客趋势</h2>
            <p>全部来自首页轮播真实曝光与点击事件统计，无任何模拟数据</p>
          </div>
          <span class="metric-pill">真实投放报表</span>
        </div>

        <div v-if="!loading && dailyTrend.length === 0" class="chart-empty">
          <el-empty description="暂无真实投放趋势记录，广告上线展示后将自动采集" :image-size="72" />
        </div>
        <div v-else ref="chartRef" class="chart-box"></div>
      </section>

      <!-- 单广告明细表 -->
      <section class="panel-card">
        <div class="card-header">
          <div>
            <h2>各广告投放效果明细</h2>
            <p>按单条广告查看当前生命周期状态、有效期、曝光、点击、UV 与 CTR</p>
          </div>
        </div>

        <div v-if="adsList.length === 0" class="chart-empty">
          <el-empty description="暂无已投放广告" :image-size="64" />
        </div>

        <div v-else class="table-wrap">
          <table class="ad-table">
            <thead>
              <tr>
                <th>广告标题</th>
                <th>状态</th>
                <th>有效期</th>
                <th class="num">可见曝光</th>
                <th class="num">点击量</th>
                <th class="num">去重访客</th>
                <th class="num">CTR</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="item in adsList"
                :key="item.advertisementId"
                :class="{ selected: selectedAdId === item.advertisementId }"
                @click="selectAdRow(item.advertisementId)"
              >
                <td class="title-col">{{ item.title || `广告 #${item.advertisementId}` }}</td>
                <td>
                  <span :class="['status-pill', (item.status || '').toLowerCase()]">
                    {{ statusLabel(item.status) }}
                  </span>
                </td>
                <td class="date-col">
                  {{ formatDate(item.startTime) }} ~ {{ formatDate(item.endTime) }}
                </td>
                <td class="num">{{ formatNum(item.impressionCount) }}</td>
                <td class="num">{{ formatNum(item.clickCount) }}</td>
                <td class="num">{{ formatNum(item.uniqueVisitors) }}</td>
                <td class="num ctr-col">{{ Number(item.ctr || 0).toFixed(2) }}%</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </main>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import * as echarts from "echarts";
import { ArrowLeft, CaretRight, DataAnalysis } from "@element-plus/icons-vue";
import { advertisementAnalyticsService } from "@/api/advertisement";

const route = useRoute();
const router = useRouter();

const rangeOptions = [
  { label: "近 7 天", value: "7d" },
  { label: "近 30 天", value: "30d" },
  { label: "近 90 天", value: "90d" },
  { label: "全部时间", value: "all" },
];

const selectedRange = ref("30d");
const selectedAdId = ref(null);
const loading = ref(true);
const summary = ref({});
const dailyTrend = ref([]);
const adsList = ref([]);
const dateWindow = ref({ startDate: "", endDate: "" });

const chartRef = ref(null);
let chartInstance = null;

const dateRangeText = computed(() => {
  if (!dateWindow.value.startDate || !dateWindow.value.endDate) return "";
  return `${dateWindow.value.startDate} ~ ${dateWindow.value.endDate}`;
});

function formatNum(val) {
  return (Number(val) || 0).toLocaleString("zh-CN");
}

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
  return map[status] || status || "--";
}

function renderChart() {
  if (!chartRef.value || dailyTrend.value.length === 0) {
    if (chartInstance) {
      chartInstance.dispose();
      chartInstance = null;
    }
    return;
  }
  if (chartInstance) chartInstance.dispose();
  chartInstance = echarts.init(chartRef.value);

  const labels = dailyTrend.value.map((d) =>
    d.statDate ? String(d.statDate).slice(5) : ""
  );

  chartInstance.setOption({
    tooltip: {
      trigger: "axis",
      backgroundColor: "rgba(15, 23, 42, 0.92)",
      borderWidth: 0,
      textStyle: { color: "#f8fafc", fontSize: 12.5 },
    },
    legend: {
      top: 0,
      right: 8,
      icon: "circle",
      textStyle: { color: "#5b6b88", fontSize: 12.5 },
    },
    grid: { left: 48, right: 48, top: 38, bottom: 28 },
    xAxis: {
      type: "category",
      data: labels,
      axisLine: { lineStyle: { color: "#e2e8f0" } },
      axisLabel: { color: "#64748b", fontSize: 11.5 },
    },
    yAxis: [
      {
        type: "value",
        name: "次数/人数",
        nameTextStyle: { color: "#64748b", fontSize: 11 },
        splitLine: { lineStyle: { color: "#eef2f8", type: "dashed" } },
        axisLabel: { color: "#64748b", fontSize: 11.5 },
      },
      {
        type: "value",
        name: "CTR (%)",
        nameTextStyle: { color: "#64748b", fontSize: 11 },
        min: 0,
        max: 100,
        splitLine: { show: false },
        axisLabel: { color: "#0d9488", fontSize: 11.5, formatter: "{value}%" },
      },
    ],
    series: [
      {
        name: "可见曝光",
        type: "line",
        smooth: 0.35,
        data: dailyTrend.value.map((d) => Number(d.impressionCount) || 0),
        itemStyle: { color: "#315fea" },
        lineStyle: { width: 3, color: "#315fea" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(49, 95, 234, 0.25)" },
            { offset: 1, color: "rgba(49, 95, 234, 0.01)" },
          ]),
        },
      },
      {
        name: "去重访客",
        type: "line",
        smooth: 0.35,
        data: dailyTrend.value.map((d) => Number(d.uniqueVisitors) || 0),
        itemStyle: { color: "#6366f1" },
        lineStyle: { width: 2.2, type: "dashed", color: "#6366f1" },
      },
      {
        name: "点击量",
        type: "bar",
        barMaxWidth: 14,
        data: dailyTrend.value.map((d) => Number(d.clickCount) || 0),
        itemStyle: { color: "#f59e0b", borderRadius: [4, 4, 0, 0] },
      },
      {
        name: "点击率 (%)",
        type: "line",
        yAxisIndex: 1,
        smooth: 0.35,
        data: dailyTrend.value.map((d) => Number(d.ctr) || 0),
        itemStyle: { color: "#14b8a6" },
        lineStyle: { width: 2.2, color: "#14b8a6" },
      },
    ],
  });
}

async function loadAnalytics() {
  loading.value = true;
  try {
    const res = await advertisementAnalyticsService({
      advertisementId: selectedAdId.value || undefined,
      range: selectedRange.value,
    });
    const data = res?.data || {};
    summary.value = data.summary || {};
    dailyTrend.value = Array.isArray(data.dailyTrend) ? data.dailyTrend : [];
    adsList.value = Array.isArray(data.ads) ? data.ads : [];
    dateWindow.value = {
      startDate: data.startDate || "",
      endDate: data.endDate || "",
    };
  } finally {
    loading.value = false;
    await nextTick();
    renderChart();
  }
}

function changeRange(val) {
  if (selectedRange.value === val) return;
  selectedRange.value = val;
  loadAnalytics();
}

function selectAdRow(id) {
  selectedAdId.value = selectedAdId.value === id ? null : id;
  loadAnalytics();
}

function handleResize() {
  if (chartInstance) chartInstance.resize();
}

function goHome() {
  router.push("/home");
}

function goAdvertiser() {
  router.push("/Advertiser");
}

function goMyAds() {
  router.push("/myAdvertisement");
}

onMounted(() => {
  window.addEventListener("resize", handleResize);
  const qId = Number(route.query.advertisementId);
  if (qId > 0) {
    selectedAdId.value = qId;
  }
  loadAnalytics();
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", handleResize);
  if (chartInstance) {
    chartInstance.dispose();
    chartInstance = null;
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

.main-content {
  max-width: 1200px;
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

.control-bar {
  padding: 14px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.control-left {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.date-range-text {
  font-size: 12.5px;
  color: #7c8aa5;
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
}

.range-btn.active {
  background: #315fea;
  color: #fff;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.kpi-label {
  font-size: 13px;
  color: #64748b;
  font-weight: 600;
}

.kpi-value {
  font-size: 26px;
  font-weight: 750;
  font-variant-numeric: tabular-nums;
}

.kpi-value.accent {
  color: #315fea;
}

.kpi-value.teal {
  color: #0d9488;
}

.kpi-sub {
  font-size: 12px;
  color: #8a97b1;
}

.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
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
  padding: 4px 11px;
  border-radius: 999px;
}

.chart-box {
  width: 100%;
  height: 320px;
}

.chart-empty {
  min-height: 220px;
  display: grid;
  place-items: center;
}

.table-wrap {
  overflow-x: auto;
}

.ad-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.ad-table th {
  text-align: left;
  padding: 10px 12px;
  color: #64748b;
  font-size: 12px;
  font-weight: 650;
  border-bottom: 1px solid #e6ecf5;
}

.ad-table td {
  padding: 12px;
  border-bottom: 1px solid #f1f5fb;
  cursor: pointer;
}

.ad-table tbody tr:hover,
.ad-table tbody tr.selected {
  background: #f4f7ff;
}

.ad-table .num {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.title-col {
  font-weight: 650;
  max-width: 260px;
}

.date-col {
  font-size: 12px;
  color: #64748b;
  white-space: nowrap;
}

.ctr-col {
  font-weight: 700;
  color: #0d9488;
}

.status-pill {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 650;
}

.status-pill.active {
  background: #e6fffa;
  color: #0f766e;
}

.status-pill.pending {
  background: #fef3c7;
  color: #b45309;
}

.status-pill.paused {
  background: #eef2ff;
  color: #4f46e5;
}

.status-pill.expired,
.status-pill.rejected {
  background: #fee2e2;
  color: #b91c1c;
}

@media (max-width: 860px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
