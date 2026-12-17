<template>
  <div class="admin-panel">
    <!-- 顶部统计概览 -->
    <section class="kpi-grid">
      <div class="kpi-card" @click="filterType = 'comment'">
        <div class="kpi-meta">
          <span class="kpi-label">待审核评论</span>
          <strong class="kpi-value accent">{{ loading ? '--' : comments.length }}</strong>
        </div>
        <span class="kpi-icon blue"><ChatDotSquare /></span>
      </div>

      <div class="kpi-card" @click="filterType = 'scrolling'">
        <div class="kpi-meta">
          <span class="kpi-label">待审核弹幕</span>
          <strong class="kpi-value">{{ loading ? '--' : scrollings.length }}</strong>
        </div>
        <span class="kpi-icon indigo"><MagicStick /></span>
      </div>
    </section>

    <!-- 审核列表卡片 -->
    <section class="table-card">
      <div class="card-toolbar">
        <div class="tab-switch" role="tablist">
          <button
            type="button"
            role="tab"
            :aria-selected="filterType === 'comment'"
            :class="['tab-btn', { active: filterType === 'comment' }]"
            @click="filterType = 'comment'"
          >
            <span>评论审核</span>
            <span class="tab-badge">{{ comments.length }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="filterType === 'scrolling'"
            :class="['tab-btn', { active: filterType === 'scrolling' }]"
            @click="filterType = 'scrolling'"
          >
            <span>弹幕审核</span>
            <span class="tab-badge">{{ scrollings.length }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="filterType === 'ad'"
            :class="['tab-btn', { active: filterType === 'ad' }]"
            @click="filterType = 'ad'"
          >
            <span>广告审核</span>
            <span class="tab-badge">{{ pendingAds.length }}</span>
          </button>
        </div>

        <div class="toolbar-right">
          <div class="search-box">
            <Search class="search-icon" />
            <input
              v-model.trim="keyword"
              type="text"
              :placeholder="filterType === 'comment' ? '搜索评论内容或发布人...' : '搜索弹幕内容...'"
            />
          </div>
          <button type="button" class="refresh-btn" :disabled="loading" @click="loadAll">
            <Refresh :class="{ spinning: loading }" />
            <span>刷新</span>
          </button>
        </div>
      </div>

      <div v-if="loading" class="skeleton-wrap">
        <el-skeleton :rows="5" animated />
      </div>

      <!-- 评论审核表格 -->
      <template v-else-if="filterType === 'comment'">
        <div v-if="filteredComments.length === 0" class="empty-wrap">
          <el-empty :description="keyword ? '未找到匹配的待审核评论' : '暂无待审核评论，社区秩序良好'" />
        </div>

        <div v-else class="table-scroll">
          <table class="data-table">
            <thead>
              <tr>
                <th style="width: 68px">序号</th>
                <th>评论内容</th>
                <th style="width: 160px">发布人</th>
                <th style="width: 170px">提交时间</th>
                <th style="width: 170px; text-align: right">审核操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(comment, index) in filteredComments" :key="comment.commentId || index">
                <td class="num-cell">{{ index + 1 }}</td>
                <td class="content-cell">{{ comment.content }}</td>
                <td>
                  <span class="user-chip">{{ comment.user?.nickname || '匿名用户' }}</span>
                </td>
                <td class="time-cell">{{ formatDateTime(comment.createTime) }}</td>
                <td class="action-cell">
                  <button
                    type="button"
                    class="op-btn approve"
                    :disabled="busyId === comment.commentId"
                    @click="approveComment(comment.commentId)"
                  >
                    通过
                  </button>
                  <button
                    type="button"
                    class="op-btn reject"
                    :disabled="busyId === comment.commentId"
                    @click="rejectComment(comment.commentId)"
                  >
                    拒绝
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>

      <!-- 弹幕审核表格 -->
      <template v-else-if="filterType === 'scrolling'">
        <div v-if="filteredScrollings.length === 0" class="empty-wrap">
          <el-empty :description="keyword ? '未找到匹配的待审核弹幕' : '暂无待审核弹幕，全部已处理完毕'" />
        </div>

        <div v-else class="table-scroll">
          <table class="data-table">
            <thead>
              <tr>
                <th style="width: 68px">序号</th>
                <th>弹幕内容</th>
                <th style="width: 180px">提交时间</th>
                <th style="width: 170px; text-align: right">审核操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(scrolling, index) in filteredScrollings" :key="scrolling.scrollingId || index">
                <td class="num-cell">{{ index + 1 }}</td>
                <td class="content-cell">
                  <span
                    class="danmu-dot"
                    :style="{ backgroundColor: scrolling.color || '#315fea' }"
                  ></span>
                  <span>{{ scrolling.content }}</span>
                </td>
                <td class="time-cell">{{ formatDateTime(scrolling.createTime) }}</td>
                <td class="action-cell">
                  <button
                    type="button"
                    class="op-btn approve"
                    :disabled="busyId === scrolling.scrollingId"
                    @click="approveScrolling(scrolling.scrollingId)"
                  >
                    通过
                  </button>
                  <button
                    type="button"
                    class="op-btn reject"
                    :disabled="busyId === scrolling.scrollingId"
                    @click="rejectScrolling(scrolling.scrollingId)"
                  >
                    拒绝
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>

      <!-- 广告审核列表 -->
      <template v-else>
        <div v-if="pendingAds.length === 0" class="empty-wrap">
          <el-empty description="暂无待审核广告" />
        </div>
        <div v-else class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>广告标题</th>
                <th>落地页</th>
                <th>提交有效期</th>
                <th class="col-actions">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="ad in pendingAds" :key="ad.advertisementId">
                <td>
                  <div class="content-cell">{{ ad.title || `广告 #${ad.advertisementId}` }}</div>
                </td>
                <td>
                  <a :href="ad.filePath" target="_blank" rel="noopener noreferrer">查看落地页</a>
                </td>
                <td class="time-cell">
                  {{ formatDateTime(ad.startTime) }} ~ {{ formatDateTime(ad.endTime) }}
                </td>
                <td class="col-actions">
                  <button
                    type="button"
                    class="op-btn approve"
                    :disabled="busyId === ad.advertisementId"
                    @click="reviewAd(ad.advertisementId, true)"
                  >
                    通过上线
                  </button>
                  <button
                    type="button"
                    class="op-btn reject"
                    :disabled="busyId === ad.advertisementId"
                    @click="reviewAd(ad.advertisementId, false)"
                  >
                    驳回退额
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { ChatDotSquare, MagicStick, Refresh, Search } from "@element-plus/icons-vue";
import {
  getCheckingCommentsService,
  rejectCommentService,
  reviewCommentService,
} from "@/api/comment";
import {
  getReviewedScrollingService,
  rejectScrollingService,
  reviewScrollingService,
} from "@/api/scrolling";
import {
  advertisementGetPendingService,
  advertisementReviewService,
} from "@/api/advertisement";

const comments = ref([]);
const scrollings = ref([]);
const pendingAds = ref([]);
const filterType = ref("comment");
const keyword = ref("");
const loading = ref(true);
const busyId = ref(null);

const filteredComments = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) return comments.value;
  return comments.value.filter(
    (c) =>
      (c.content || "").toLowerCase().includes(kw) ||
      (c.user?.nickname || "").toLowerCase().includes(kw)
  );
});

const filteredScrollings = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) return scrollings.value;
  return scrollings.value.filter((s) => (s.content || "").toLowerCase().includes(kw));
});

function formatDateTime(raw) {
  if (!raw) return "--";
  const str = String(raw).replace("T", " ");
  return str.length >= 16 ? str.substring(0, 16) : str;
}

async function loadAll() {
  loading.value = true;
  try {
    const [commentRes, scrollingRes, adRes] = await Promise.allSettled([
      getCheckingCommentsService(),
      getReviewedScrollingService(),
      advertisementGetPendingService(),
    ]);
    comments.value =
      commentRes.status === "fulfilled" && Array.isArray(commentRes.value?.data)
        ? commentRes.value.data
        : [];
    scrollings.value =
      scrollingRes.status === "fulfilled" && Array.isArray(scrollingRes.value?.data)
        ? scrollingRes.value.data
        : [];
    pendingAds.value =
      adRes.status === "fulfilled" && Array.isArray(adRes.value?.data)
        ? adRes.value.data
        : [];
  } finally {
    loading.value = false;
  }
}

async function approveComment(commentId) {
  busyId.value = commentId;
  try {
    await reviewCommentService(commentId);
    ElMessage.success("已通过该评论");
    const res = await getCheckingCommentsService();
    comments.value = Array.isArray(res?.data) ? res.data : [];
  } finally {
    busyId.value = null;
  }
}

async function rejectComment(commentId) {
  busyId.value = commentId;
  try {
    await rejectCommentService(commentId);
    ElMessage.warning("已拒绝该评论");
    const res = await getCheckingCommentsService();
    comments.value = Array.isArray(res?.data) ? res.data : [];
  } finally {
    busyId.value = null;
  }
}

async function approveScrolling(scrollingId) {
  busyId.value = scrollingId;
  try {
    await reviewScrollingService(scrollingId);
    ElMessage.success("已通过该弹幕");
    const res = await getReviewedScrollingService();
    scrollings.value = Array.isArray(res?.data) ? res.data : [];
  } finally {
    busyId.value = null;
  }
}

async function rejectScrolling(scrollingId) {
  busyId.value = scrollingId;
  try {
    await rejectScrollingService(scrollingId);
    ElMessage.warning("已拒绝该弹幕");
    const res = await getReviewedScrollingService();
    scrollings.value = Array.isArray(res?.data) ? res.data : [];
  } finally {
    busyId.value = null;
  }
}

async function reviewAd(advertisementId, approved) {
  busyId.value = advertisementId;
  try {
    const res = await advertisementReviewService(advertisementId, approved);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "审核操作失败");
      return;
    }
    ElMessage.success(approved ? "广告已审核通过并上线" : "广告已驳回，额度已退回给广告主");
    const listRes = await advertisementGetPendingService();
    pendingAds.value = Array.isArray(listRes?.data) ? listRes.data : [];
  } finally {
    busyId.value = null;
  }
}

onMounted(loadAll);
</script>

<style scoped>
.admin-panel {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 280px));
  gap: 16px;
}

.kpi-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  padding: 18px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  cursor: pointer;
  box-shadow: 0 4px 14px rgba(23, 34, 58, 0.03);
  transition: border-color 0.18s ease, transform 0.18s ease;
}

.kpi-card:hover {
  border-color: #bfd1fb;
  transform: translateY(-2px);
}

.kpi-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.kpi-label {
  font-size: 13px;
  font-weight: 600;
  color: #6b7a99;
}

.kpi-value {
  font-size: 26px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.kpi-value.accent {
  color: #315fea;
}

.kpi-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: grid;
  place-items: center;
}

.kpi-icon svg {
  width: 22px;
  height: 22px;
}

.kpi-icon.blue {
  background: #eef3ff;
  color: #254ecb;
}

.kpi-icon.indigo {
  background: #efeafe;
  color: #5b3df5;
}

.table-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
  overflow: hidden;
}

.card-toolbar {
  padding: 16px 20px;
  border-bottom: 1px solid #eef2f8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.tab-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #eef2f8;
}

.tab-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border: none;
  background: transparent;
  color: #4c5a73;
  font-size: 13.5px;
  font-weight: 650;
  padding: 7px 14px;
  border-radius: 8px;
  cursor: pointer;
}

.tab-btn.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.tab-badge {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #e2e8f4;
  color: #4c5a73;
}

.tab-btn.active .tab-badge {
  background: #315fea;
  color: #fff;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 0 12px;
  height: 36px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #f8faff;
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
  width: 190px;
}

.refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #3f4f6b;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.refresh-btn svg {
  width: 14px;
  height: 14px;
}

.refresh-btn:hover:not(:disabled) {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f5f8ff;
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

.skeleton-wrap,
.empty-wrap {
  padding: 28px 20px;
}

.table-scroll {
  overflow-x: auto;
}

.data-table {
  width: 100%;
  border-collapse: collapse;
}

.data-table th {
  padding: 13px 20px;
  text-align: left;
  font-size: 12.5px;
  font-weight: 700;
  color: #6b7a99;
  background: #f8faff;
  border-bottom: 1px solid #eef2f8;
}

.data-table td {
  padding: 14px 20px;
  font-size: 14px;
  color: #2c3a54;
  border-bottom: 1px solid #f2f5fa;
  vertical-align: middle;
}

.data-table tbody tr:hover {
  background: #fafcff;
}

.num-cell {
  color: #7c8aa5;
  font-variant-numeric: tabular-nums;
}

.content-cell {
  line-height: 1.55;
  word-break: break-word;
}

.danmu-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 8px;
  border: 1px solid rgba(23, 34, 58, 0.18);
  vertical-align: middle;
}

.user-chip {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 999px;
  background: #f1f5fb;
  color: #3f4f6b;
  font-size: 13px;
  font-weight: 600;
}

.time-cell {
  font-size: 13px;
  color: #7c8aa5;
  font-variant-numeric: tabular-nums;
}

.action-cell {
  text-align: right;
  white-space: nowrap;
}

.op-btn {
  padding: 6px 14px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  margin-left: 8px;
  transition: all 0.18s ease;
}

.op-btn.approve {
  border: 1px solid #b9e8ce;
  background: #eaf8f0;
  color: #16794c;
}

.op-btn.approve:hover:not(:disabled) {
  background: #16794c;
  border-color: #16794c;
  color: #fff;
}

.op-btn.reject {
  border: 1px solid #f7cdd2;
  background: #fff2f3;
  color: #c93b4b;
}

.op-btn.reject:hover:not(:disabled) {
  background: #e14455;
  border-color: #e14455;
  color: #fff;
}

.op-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
