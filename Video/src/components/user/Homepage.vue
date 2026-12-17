<template>
  <div class="home-page">
    <!-- 顶部导航栏 -->
    <header class="top-nav">
      <div class="nav-inner">
        <div class="brand" @click="resetView" title="回到首页顶部">
          <span class="brand-mark" aria-hidden="true">
            <CaretRight />
          </span>
          <span class="brand-name">VideoHub</span>
        </div>

        <form class="search-form" @submit.prevent="applySearch">
          <Search class="search-icon" aria-hidden="true" />
          <input
            v-model.trim="searchInput"
            type="text"
            class="search-input"
            placeholder="搜索视频标题、简介或创作者..."
            aria-label="搜索视频"
          />
          <button
            v-if="searchInput || activeKeyword"
            type="button"
            class="clear-btn"
            aria-label="清空搜索"
            @click="clearSearch"
          >
            <Close />
          </button>
          <button type="submit" class="search-submit">搜索</button>
        </form>

        <div class="nav-actions">
          <div
            class="msg-btn-wrap"
            style="position: relative; display: inline-flex; align-items: center; justify-content: center; width: 38px; height: 38px; flex-shrink: 0;"
          >
            <button
              type="button"
              class="icon-action-btn"
              :title="unreadCount > 0 ? `消息中心（${unreadCount} 条未读）` : '消息中心'"
              aria-label="消息中心"
              @click="chat"
            >
              <ChatDotRound />
            </button>
            <span
              v-if="unreadCount > 0"
              class="msg-unread-num"
              style="position: absolute; top: -5px; right: -5px; min-width: 19px; height: 19px; padding: 0 5px; display: inline-flex; align-items: center; justify-content: center; background: #ef4444; color: #ffffff; font-size: 11px; font-weight: 700; line-height: 1; border-radius: 999px; border: 2px solid #ffffff; box-shadow: 0 2px 6px rgba(239, 68, 68, 0.4); pointer-events: none; z-index: 2;"
            >
              {{ unreadCount > 99 ? '99+' : unreadCount }}
            </span>
          </div>

          <button
            v-if="user.roleId === 1"
            type="button"
            class="role-btn"
            @click="goCreateHome"
          >
            创作中心
          </button>
          <button
            v-if="user.roleId === 3"
            type="button"
            class="role-btn"
            @click="goAdHome"
          >
            广告中心
          </button>

          <button type="button" class="user-pill" @click="go" title="个人中心">
            <img
              class="user-avatar"
              :src="user.avatar || defaultAvatar"
              alt="用户头像"
              @error="onAvatarError"
            />
            <span class="user-nickname">{{ user.nickname || '个人中心' }}</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 精选广告轮播区域（具备免广告权限 permissionList 含 2 时自动隐藏） -->
      <section v-if="!isAdFree && (adsLoading || ads.length > 0)" class="ad-section" aria-label="精选推广">
        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">精选推广</h2>
            <span v-if="!adsLoading" class="section-badge">
              随机轮播 · {{ ads.length }} 条广告
            </span>
          </div>
          <button
            type="button"
            class="ghost-btn"
            :disabled="adsLoading"
            @click="loadAds"
          >
            <Refresh :class="{ spinning: adsLoading }" />
            <span>换一批</span>
          </button>
        </div>

        <div v-if="adsLoading" class="ad-skeleton">
          <el-skeleton animated :rows="0">
            <template #template>
              <el-skeleton-item variant="image" class="ad-skeleton-box" />
            </template>
          </el-skeleton>
        </div>

        <el-carousel
          v-else
          class="ad-carousel"
          :interval="4500"
          :autoplay="ads.length > 1"
          :arrow="ads.length > 1 ? 'hover' : 'never'"
          :indicator-position="ads.length > 1 ? 'outside' : 'none'"
          trigger="click"
          height="280px"
          @change="onAdCarouselChange"
        >
          <el-carousel-item
            v-for="(item, idx) in ads"
            :key="item.advertisementId || idx"
          >
            <article class="ad-slide" @click="goToAdvertisement(item)">
              <div
                class="ad-backdrop"
                :style="{ backgroundImage: item.coverImg ? `url(${item.coverImg})` : 'none' }"
                aria-hidden="true"
              ></div>

              <div class="ad-media">
                <img
                  :src="item.coverImg || defaultAvatar"
                  :alt="item.title || '广告封面'"
                  class="ad-cover"
                  @error="onCoverError"
                />
                <span class="ad-corner-tag">广告</span>
              </div>

              <div class="ad-copy">
                <div class="ad-copy-top">
                  <span class="ad-pill">推广精选</span>
                  <span class="ad-index">
                    {{ String(idx + 1).padStart(2, '0') }} / {{ String(ads.length).padStart(2, '0') }}
                  </span>
                </div>

                <h3 class="ad-title" :title="item.title">
                  {{ item.title || '精选合作推广' }}
                </h3>
                <p class="ad-desc">
                  {{ item.description || '点击查看合作推广详情，发现更多精彩活动与优质内容。' }}
                </p>

                <div class="ad-copy-footer">
                  <span class="ad-stat">
                    <View />
                    <span>{{ Number(item.impressionCount || 0) }} 次曝光 · {{ Number(item.clickCount ?? item.viewCount ?? 0) }} 次点击</span>
                  </span>

                  <span class="ad-cta">
                    <span>查看详情</span>
                    <ArrowRight />
                  </span>
                </div>
              </div>
            </article>
          </el-carousel-item>
        </el-carousel>
      </section>

      <!-- 视频列表展示区域 -->
      <section class="video-section" aria-label="视频列表">
        <!-- 频道模式切换（发现 / 关注动态 / 我的收藏） -->
        <div class="feed-tabs-bar">
          <div class="feed-tabs" role="tablist">
            <button
              type="button"
              role="tab"
              :aria-selected="feedTab === 'discover'"
              :class="['feed-tab', { active: feedTab === 'discover' }]"
              @click="switchFeedTab('discover')"
            >
              发现视频
            </button>
            <button
              v-if="user.userId"
              type="button"
              role="tab"
              :aria-selected="feedTab === 'following'"
              :class="['feed-tab', { active: feedTab === 'following' }]"
              @click="switchFeedTab('following')"
            >
              关注动态
            </button>
            <button
              v-if="user.userId"
              type="button"
              role="tab"
              :aria-selected="feedTab === 'favorites'"
              :class="['feed-tab', { active: feedTab === 'favorites' }]"
              @click="switchFeedTab('favorites')"
            >
              我的收藏
            </button>
          </div>
        </div>

        <!-- 分区筛选条（仅发现模式展示） -->
        <div v-if="feedTab === 'discover' && categories.length > 0" class="category-bar" role="group" aria-label="视频分区">
          <button
            type="button"
            :class="['cat-pill', { active: !activeCategory }]"
            @click="selectCategory('')"
          >
            全部
          </button>
          <button
            v-for="cat in categories"
            :key="cat"
            type="button"
            :class="['cat-pill', { active: activeCategory === cat }]"
            @click="selectCategory(cat)"
          >
            {{ cat }}
          </button>
        </div>

        <div class="section-header">
          <div class="section-title-group">
            <h2 class="section-title">
              <template v-if="feedTab === 'following'">关注创作者的最新动态</template>
              <template v-else-if="feedTab === 'favorites'">我收藏的视频</template>
              <template v-else-if="activeKeyword">“{{ activeKeyword }}” 的全库搜索结果</template>
              <template v-else-if="activeCategory">{{ activeCategory }} 分区视频</template>
              <template v-else>推荐视频</template>
            </h2>
            <span v-if="!videosLoading && !isRecommendMode" class="section-badge">
              共 {{ totalVideos }} 个视频
            </span>
            <span v-else-if="!videosLoading" class="section-badge">
              为你推荐 {{ videos.length }} 条
            </span>
            <button
              v-if="feedTab === 'discover' && (activeKeyword || activeCategory)"
              type="button"
              class="reset-link"
              @click="clearSearch"
            >
              查看全部
            </button>
          </div>

          <div class="section-controls">
            <div v-if="feedTab === 'discover'" class="sort-switch" role="group" aria-label="排序方式">
              <button
                type="button"
                :class="['sort-btn', { active: sortMode === 'recommended' && !activeKeyword }]"
                @click="changeSort('recommended')"
              >
                综合推荐
              </button>
              <button
                type="button"
                :class="['sort-btn', { active: sortMode === 'latest' }]"
                @click="changeSort('latest')"
              >
                最新发布
              </button>
              <button
                type="button"
                :class="['sort-btn', { active: sortMode === 'popular' }]"
                @click="changeSort('popular')"
              >
                最多播放
              </button>
            </div>

            <button
              type="button"
              class="refresh-videos-btn"
              :disabled="videosLoading || videosRefreshing"
              @click="refreshVideos"
            >
              <Refresh :class="{ spinning: videosRefreshing }" />
              <span>{{ videosRefreshing ? '刷新中...' : (isRecommendMode ? '换一批' : '刷新列表') }}</span>
            </button>
          </div>
        </div>

        <!-- 骨架屏 -->
        <div v-if="videosLoading" class="video-grid">
          <div v-for="n in 12" :key="n" class="video-card skeleton-card">
            <el-skeleton animated>
              <template #template>
                <el-skeleton-item variant="image" class="skeleton-thumb" />
                <div class="skeleton-body">
                  <el-skeleton-item variant="h3" style="width: 85%; height: 18px;" />
                  <el-skeleton-item variant="text" style="width: 60%; margin-top: 10px;" />
                  <div class="skeleton-meta">
                    <el-skeleton-item variant="circle" style="width: 24px; height: 24px;" />
                    <el-skeleton-item variant="text" style="width: 40%;" />
                  </div>
                </div>
              </template>
            </el-skeleton>
          </div>
        </div>

        <!-- 空状态 -->
        <div v-else-if="videos.length === 0" class="empty-state">
          <el-empty
            :description="
              feedTab === 'following'
                ? '你关注的创作者暂时还没有发布视频，去发现页关注更多 UP 主吧'
                : feedTab === 'favorites'
                  ? '还没有收藏过视频，在播放页点击收藏即可在这里随时回访'
                  : activeKeyword
                    ? '未在全库中找到匹配的视频，换个关键词试试吧'
                    : '暂无视频内容'
            "
          >
            <el-button
              v-if="feedTab !== 'discover' || activeKeyword || activeCategory"
              type="primary"
              @click="resetView"
            >
              返回发现视频
            </el-button>
          </el-empty>
        </div>

        <!-- 视频网格 -->
        <template v-else>
          <div :class="['video-grid', { 'is-refreshing': videosRefreshing }]">
            <article
              v-for="video in videos"
              :key="video.videoId"
              class="video-card"
              tabindex="0"
              @click="goToVideoPage(video.videoId)"
              @keyup.enter="goToVideoPage(video.videoId)"
            >
              <div class="thumb-wrap">
                <img
                  class="thumbnail"
                  :src="video.coverImg || defaultAvatar"
                  :alt="video.title || '视频封面'"
                  loading="lazy"
                  @error="onCoverError"
                />
                <div class="thumb-overlay" aria-hidden="true">
                  <span class="play-badge">
                    <CaretRight />
                  </span>
                </div>
                <span v-if="video.category" class="category-chip">
                  {{ video.category }}
                </span>
                <span v-if="video.formattedDate" class="date-chip">
                  <Clock />
                  <span>{{ video.formattedDate }}</span>
                </span>
              </div>

              <div class="card-body">
                <h3 class="video-title" :title="video.title">
                  {{ video.title || '未命名视频' }}
                </h3>
                <p v-if="video.description" class="video-desc" :title="video.description">
                  {{ video.description }}
                </p>

                <div class="card-meta">
                  <div class="uploader-info">
                    <img
                      class="uploader-avatar"
                      :src="video.uploaderAvatar || defaultAvatar"
                      :alt="video.uploaderNickname"
                      @error="onAvatarError"
                    />
                    <span class="uploader-name" :title="video.uploaderNickname">
                      {{ video.uploaderNickname || '匿名创作者' }}
                    </span>
                  </div>
                  <span class="watch-hint">
                    {{ Number(video.viewCount || 0).toLocaleString('zh-CN') }} 播放
                  </span>
                </div>
              </div>
            </article>
          </div>

          <!-- 推荐模式：换一批；列表/搜索/关注/收藏模式：按需加载更多（不渲染海量页码） -->
          <div v-if="isRecommendMode" class="bottom-refresh-bar">
            <button
              type="button"
              class="bottom-refresh-btn"
              :disabled="videosRefreshing"
              @click="refreshVideos"
            >
              <Refresh :class="{ spinning: videosRefreshing }" />
              <span>{{ videosRefreshing ? '正在为你换一批推荐...' : '换一批推荐视频' }}</span>
            </button>
          </div>

          <div v-else-if="hasMore" class="bottom-refresh-bar">
            <button
              type="button"
              class="bottom-refresh-btn"
              :disabled="loadingMore"
              @click="loadMoreVideos"
            >
              <span>{{ loadingMore ? '正在加载更多...' : `加载更多（已展示 ${videos.length} / ${totalVideos}）` }}</span>
            </button>
          </div>
        </template>
      </section>
    </main>
  </div>
</template>

<script setup>
import { computed, onBeforeMount, onBeforeUnmount, onMounted, ref } from "vue";
import {
  ArrowRight,
  CaretRight,
  ChatDotRound,
  Clock,
  Close,
  Refresh,
  Search,
  View,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  videoFavoritesService,
  videoFeedService,
  videoFollowingFeedService,
  videoRecommendService,
} from "@/api/video";
import { userGetByUserId, userMeService } from "@/api/user";
import {
  adClickService,
  adImpressionService,
  advertisementGetRandomListService,
  advertisementGetRandomService,
} from "@/api/advertisement";
import { getMessageContactsService } from "@/api/message";

const AD_CAROUSEL_COUNT = 3;
const RECOMMEND_VIDEO_COUNT = 12;

const userInfoStore = useUserInfoStore();
const user = ref({});
const videos = ref([]);
const ads = ref([]);
const videosLoading = ref(true);
const videosRefreshing = ref(false);
const adsLoading = ref(true);
const unreadCount = ref(0);
const uploaderCache = new Map();
let unreadPollTimer = null;

const searchInput = ref("");
const activeKeyword = ref("");
const activeCategory = ref("");
const categories = ref([]);
const feedTab = ref("discover"); // 'discover' | 'following' | 'favorites'
const sortMode = ref("recommended"); // 'recommended' | 'latest' | 'popular'
const currentPage = ref(1);
const pageSize = RECOMMEND_VIDEO_COUNT;
const totalVideos = ref(0);
const hasMore = ref(false);
const loadingMore = ref(false);

const isAdFree = computed(
  () =>
    Array.isArray(user.value?.permissionList) &&
    user.value.permissionList.map(Number).includes(2)
);

const isRecommendMode = computed(
  () => feedTab.value === "discover" && sortMode.value === "recommended" && !activeKeyword.value
);

function formatDate(rawTime) {
  if (!rawTime) return "";
  const str = String(rawTime);
  return str.length >= 10 ? str.substring(0, 10) : str;
}

function applySearch() {
  activeKeyword.value = searchInput.value.trim();
  feedTab.value = "discover";
  if (activeKeyword.value && sortMode.value === "recommended") {
    sortMode.value = "latest";
  }
  currentPage.value = 1;
  loadVideos(false);
}

function clearSearch() {
  searchInput.value = "";
  activeKeyword.value = "";
  activeCategory.value = "";
  sortMode.value = "recommended";
  currentPage.value = 1;
  loadVideos(false);
}

function selectCategory(cat) {
  if (activeCategory.value === cat) return;
  activeCategory.value = cat;
  currentPage.value = 1;
  loadVideos(false);
}

function changeSort(nextSort) {
  if (nextSort === "recommended") {
    searchInput.value = "";
    activeKeyword.value = "";
  }
  if (sortMode.value === nextSort && nextSort !== "recommended") return;
  sortMode.value = nextSort;
  currentPage.value = 1;
  loadVideos(false);
}

function switchFeedTab(tab) {
  if (feedTab.value === tab) return;
  feedTab.value = tab;
  currentPage.value = 1;
  loadVideos(false);
}

function resetView() {
  feedTab.value = "discover";
  searchInput.value = "";
  activeKeyword.value = "";
  activeCategory.value = "";
  sortMode.value = "recommended";
  currentPage.value = 1;
  loadVideos(false);
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function go() {
  window.open(`/PersonalInformation`, "_blank");
}

function goCreateHome() {
  window.open(`/CreatHome`, "_blank");
}

function goAdHome() {
  window.open("/Advertiser", "_blank");
}

function chat() {
  window.open(`/im`, "_blank");
}

function goToVideoPage(videoId) {
  if (!videoId) return;
  const source = activeKeyword.value.trim() ? "站内搜索" : "首页推荐";
  window.open(
    `/Videopage?videoId=${videoId}&source=${encodeURIComponent(source)}`,
    "_blank"
  );
}

const recordedAdImpressions = new Set();

function getAdVisitorKey() {
  try {
    let key = localStorage.getItem("vh_viewer_key");
    if (!key) {
      key = `v_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`;
      localStorage.setItem("vh_viewer_key", key);
    }
    return key;
  } catch {
    return "guest";
  }
}

function trackAdImpression(adItem) {
  const adId = adItem?.advertisementId;
  if (!adId || recordedAdImpressions.has(adId)) return;
  recordedAdImpressions.add(adId);
  adImpressionService(adId, getAdVisitorKey())
    .then(() => {
      if (typeof adItem.impressionCount === "number") {
        adItem.impressionCount += 1;
      }
    })
    .catch(() => {});
}

function onAdCarouselChange(index) {
  const item = ads.value?.[index];
  if (item) {
    trackAdImpression(item);
  }
}

async function goToAdvertisement(adItem) {
  if (!adItem) return;
  if (adItem.advertisementId) {
    try {
      await adClickService(adItem.advertisementId, getAdVisitorKey());
      if (typeof adItem.clickCount === "number") {
        adItem.clickCount += 1;
      }
      if (typeof adItem.viewCount === "number") {
        adItem.viewCount += 1;
      }
    } catch (e) {
      // 点击统计失败不阻断跳转
    }
  }
  if (adItem.filePath) {
    window.open(adItem.filePath, "_blank");
  }
}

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

async function loadAds() {
  if (isAdFree.value) {
    ads.value = [];
    adsLoading.value = false;
    return;
  }
  adsLoading.value = true;
  try {
    const res = await advertisementGetRandomListService(AD_CAROUSEL_COUNT);
    if (Array.isArray(res?.data)) {
      ads.value = res.data.slice(0, AD_CAROUSEL_COUNT);
      if (ads.value.length > 0) {
        trackAdImpression(ads.value[0]);
      }
      return;
    }
  } catch (e) {
    // 兼容未重启后端时的降级逻辑：调用单条随机广告接口尝试去重凑齐 3 条
  } finally {
    adsLoading.value = false;
  }

  // Fallback: fetch individual random ads and deduplicate up to 3
  adsLoading.value = true;
  try {
    const collected = new Map();
    for (let attempt = 0; attempt < 6 && collected.size < AD_CAROUSEL_COUNT; attempt++) {
      const singleRes = await advertisementGetRandomService();
      const item = singleRes?.data;
      if (item && item.advertisementId && !collected.has(item.advertisementId)) {
        collected.set(item.advertisementId, item);
      }
    }
    ads.value = Array.from(collected.values());
  } catch (e) {
    ads.value = [];
  } finally {
    adsLoading.value = false;
  }
}

async function loadVideos(isRefresh = false, append = false) {
  if (append) {
    loadingMore.value = true;
  } else if (isRefresh) {
    videosRefreshing.value = true;
  } else {
    videosLoading.value = true;
  }

  try {
    let result;
    if (isRecommendMode.value) {
      const excludeIds = isRefresh
        ? videos.value.map((v) => v.videoId).filter((id) => id != null)
        : [];
      result = await videoRecommendService({
        category: activeCategory.value,
        excludeIds,
        limit: pageSize,
      });
      const data = result?.data || {};
      const rawList = Array.isArray(data.items) ? data.items : [];
      if (Array.isArray(data.categories) && data.categories.length > 0) {
        categories.value = data.categories;
      }
      totalVideos.value = rawList.length;
      hasMore.value = false;
      videos.value = rawList.map((item) => ({
        ...item,
        formattedDate: formatDate(item.uploadTime),
        uploaderNickname: item.uploaderNickname || "匿名创作者",
        uploaderAvatar: item.uploaderAvatar || "",
      }));
      return;
    }

    if (feedTab.value === "following") {
      result = await videoFollowingFeedService({
        page: currentPage.value,
        pageSize,
      });
    } else if (feedTab.value === "favorites") {
      result = await videoFavoritesService({
        page: currentPage.value,
        pageSize,
      });
    } else {
      result = await videoFeedService({
        keyword: activeKeyword.value,
        category: activeCategory.value,
        sort: sortMode.value === "recommended" ? "latest" : sortMode.value,
        page: currentPage.value,
        pageSize,
      });
    }

    const data = result?.data || {};
    const rawList = Array.isArray(data.items) ? data.items : [];
    totalVideos.value = Number(data.total) || rawList.length;
    hasMore.value = Boolean(data.hasMore);
    if (Array.isArray(data.categories) && data.categories.length > 0) {
      categories.value = data.categories;
    }

    const mapped = rawList.map((item) => ({
      ...item,
      formattedDate: formatDate(item.uploadTime),
      uploaderNickname: item.uploaderNickname || "匿名创作者",
      uploaderAvatar: item.uploaderAvatar || "",
    }));

    if (append) {
      const seen = new Set(videos.value.map((v) => v.videoId));
      videos.value = [...videos.value, ...mapped.filter((v) => !seen.has(v.videoId))];
    } else {
      videos.value = mapped;
    }
  } catch (e) {
    if (!isRefresh && !append) {
      videos.value = [];
      totalVideos.value = 0;
      hasMore.value = false;
    }
  } finally {
    videosLoading.value = false;
    videosRefreshing.value = false;
    loadingMore.value = false;
  }
}

async function refreshVideos() {
  if (videosLoading.value || videosRefreshing.value) return;
  currentPage.value = 1;
  await loadVideos(true, false);
}

async function loadMoreVideos() {
  if (loadingMore.value || !hasMore.value) return;
  currentPage.value += 1;
  await loadVideos(false, true);
}

async function loadUnreadCount() {
  const uid = user.value?.userId;
  if (!uid) {
    unreadCount.value = 0;
    return;
  }
  try {
    const res = await getMessageContactsService(uid);
    if (res?.code === 0 && Array.isArray(res.data)) {
      unreadCount.value = res.data.reduce(
        (sum, item) => sum + (Number(item.unreadCount) || 0),
        0
      );
    }
  } catch {
    // 忽略未读数拉取异常
  }
}

async function syncCurrentUser() {
  if (!user.value?.userId) return;
  try {
    const res = await userMeService();
    if (res?.code === 0 && res.data) {
      user.value = res.data;
      userInfoStore.setInfo(res.data);
      if (isAdFree.value) {
        ads.value = [];
        adsLoading.value = false;
      } else if (!adsLoading.value && ads.value.length === 0) {
        loadAds();
      }
    }
  } catch {
    // 忽略未登录或会话过期拉取失败
  }
}

function handleVisibilityOrFocus() {
  if (!document.hidden) {
    syncCurrentUser();
    loadUnreadCount();
  }
}

onBeforeMount(async () => {
  user.value = userInfoStore.info || {};
  if (isAdFree.value) {
    adsLoading.value = false;
  }
  loadVideos();
  loadUnreadCount();
  if (user.value?.userId) {
    await syncCurrentUser();
  }
  if (!isAdFree.value) {
    loadAds();
  }
});

onMounted(() => {
  window.addEventListener("focus", handleVisibilityOrFocus);
  document.addEventListener("visibilitychange", handleVisibilityOrFocus);
  unreadPollTimer = setInterval(() => {
    if (!document.hidden) {
      loadUnreadCount();
    }
  }, 15000);
});

onBeforeUnmount(() => {
  window.removeEventListener("focus", handleVisibilityOrFocus);
  document.removeEventListener("visibilitychange", handleVisibilityOrFocus);
  if (unreadPollTimer) {
    clearInterval(unreadPollTimer);
    unreadPollTimer = null;
  }
});
</script>

<style scoped>
.feed-tabs-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.feed-tabs {
  display: inline-flex;
  padding: 4px;
  border-radius: 12px;
  background: #e9eef7;
  border: 1px solid #dce3ef;
  gap: 2px;
}

.feed-tab {
  border: none;
  background: transparent;
  color: #52627f;
  font-size: 13.5px;
  font-weight: 650;
  padding: 7px 16px;
  border-radius: 9px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.feed-tab.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 2px 6px rgba(23, 34, 58, 0.08);
}

.category-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.cat-pill {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #475569;
  font-size: 12.5px;
  font-weight: 600;
  padding: 5px 13px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.cat-pill:hover {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f4f7ff;
}

.cat-pill.active {
  border-color: #315fea;
  background: #315fea;
  color: #fff;
}

.category-chip {
  position: absolute;
  left: 10px;
  top: 10px;
  padding: 3px 9px;
  border-radius: 6px;
  background: rgba(15, 27, 51, 0.72);
  color: #f8faff;
  font-size: 11px;
  font-weight: 600;
  backdrop-filter: blur(4px);
}

.pagination-wrap {
  margin-top: 28px;
  display: flex;
  justify-content: center;
}

.home-page,
.home-page * {
  box-sizing: border-box;
}

.home-page {
  min-height: 100vh;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

/* 顶部导航栏 */
.top-nav {
  position: sticky;
  top: 0;
  z-index: 50;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #e3e9f4;
}

.nav-inner {
  max-width: 1380px;
  margin: 0 auto;
  padding: 12px 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  flex-shrink: 0;
  user-select: none;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
  box-shadow: 0 4px 12px rgba(49, 95, 234, 0.25);
}

.brand-mark svg {
  width: 22px;
  height: 22px;
}

.brand-name {
  font-size: 20px;
  font-weight: 750;
  letter-spacing: -0.03em;
  color: #17223a;
}

/* 搜索框 */
.search-form {
  flex: 1;
  max-width: 520px;
  display: flex;
  align-items: center;
  background: #f1f4fa;
  border: 1.5px solid transparent;
  border-radius: 999px;
  padding: 4px 6px 4px 16px;
  transition: border-color 0.2s ease, background-color 0.2s ease, box-shadow 0.2s ease;
}

.search-form:focus-within {
  background: #fff;
  border-color: #315fea;
  box-shadow: 0 0 0 3px rgba(49, 95, 234, 0.12);
}

.search-icon {
  width: 17px;
  height: 17px;
  color: #6b7a99;
  flex-shrink: 0;
}

.search-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  padding: 8px 10px;
  font-size: 14px;
  color: #17223a;
}

.search-input::placeholder {
  color: #8b98b2;
}

.clear-btn {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #7c8aa5;
  cursor: pointer;
  margin-right: 4px;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.clear-btn:hover {
  background: #e2e8f4;
  color: #17223a;
}

.clear-btn svg {
  width: 14px;
  height: 14px;
}

.search-submit {
  border: none;
  border-radius: 999px;
  background: #315fea;
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  padding: 8px 18px;
  cursor: pointer;
  transition: background-color 0.2s ease, transform 0.15s ease;
}

.search-submit:hover {
  background: #254ecb;
}

/* 右侧操作区 */
.nav-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.msg-btn-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
}

.icon-action-btn {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  padding: 0;
  border-radius: 50%;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #42526e;
  cursor: pointer;
  transition: all 0.2s ease;
}

.msg-unread-num {
  position: absolute;
  top: -5px;
  right: -5px;
  min-width: 19px;
  height: 19px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #ef4444;
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
  border-radius: 999px;
  border: 2px solid #ffffff;
  box-shadow: 0 2px 6px rgba(239, 68, 68, 0.4);
  pointer-events: none;
  z-index: 2;
  font-variant-numeric: tabular-nums;
}

.icon-action-btn svg {
  width: 18px;
  height: 18px;
}

.icon-action-btn:hover {
  color: #315fea;
  border-color: #b8c9f9;
  background: #f0f4ff;
}

.role-btn {
  border: 1px solid #d5e0fa;
  background: #eef3ff;
  color: #254ecb;
  font-size: 13px;
  font-weight: 600;
  padding: 8px 14px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.role-btn:hover {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.user-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px 4px 4px;
  border: 1px solid #dce3ef;
  border-radius: 999px;
  background: #fff;
  cursor: pointer;
  transition: all 0.2s ease;
}

.user-pill:hover {
  border-color: #b8c9f9;
  box-shadow: 0 2px 8px rgba(23, 34, 58, 0.06);
}

.user-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e5ebf5;
}

.user-nickname {
  font-size: 13px;
  font-weight: 600;
  color: #17223a;
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 主内容区 */
.main-content {
  max-width: 1380px;
  margin: 0 auto;
  padding: 24px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 32px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.section-title-group {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.section-title {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  color: #17223a;
  letter-spacing: -0.02em;
}

.section-badge {
  font-size: 12px;
  font-weight: 600;
  color: #4c5a73;
  background: #e9eef7;
  padding: 4px 10px;
  border-radius: 999px;
}

.reset-link {
  border: none;
  background: transparent;
  color: #315fea;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  padding: 2px 6px;
}

.reset-link:hover {
  text-decoration: underline;
}

.ghost-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #42526e;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.ghost-btn svg {
  width: 14px;
  height: 14px;
}

.ghost-btn:hover:not(:disabled) {
  color: #315fea;
  border-color: #b8c9f9;
  background: #f5f8ff;
}

.ghost-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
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

/* 广告轮播区 */
.ad-skeleton-box {
  width: 100%;
  height: 280px;
  border-radius: 18px;
}

.ad-carousel :deep(.el-carousel__container) {
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 12px 32px rgba(15, 29, 58, 0.1);
}

.ad-carousel :deep(.el-carousel__indicators--outside) {
  margin-top: 10px;
}

.ad-carousel :deep(.el-carousel__button) {
  width: 22px;
  height: 4px;
  border-radius: 999px;
  background-color: #b8c4db;
}

.ad-carousel :deep(.is-active .el-carousel__button) {
  background-color: #315fea;
  width: 34px;
}

.ad-slide {
  position: relative;
  height: 100%;
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  background: #0f1b33;
  color: #f7faff;
  cursor: pointer;
  overflow: hidden;
}

.ad-backdrop {
  position: absolute;
  inset: -20px;
  background-size: cover;
  background-position: center;
  filter: blur(28px) brightness(0.45);
  transform: scale(1.1);
  z-index: 0;
}

.ad-media {
  position: relative;
  z-index: 1;
  height: 100%;
  overflow: hidden;
  background: rgba(8, 15, 30, 0.55);
}

.ad-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.45s ease;
}

.ad-slide:hover .ad-cover {
  transform: scale(1.04);
}

.ad-corner-tag {
  position: absolute;
  top: 14px;
  left: 14px;
  padding: 4px 10px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  background: rgba(12, 20, 38, 0.72);
  color: #e2ebff;
  border: 1px solid rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(6px);
}

.ad-copy {
  position: relative;
  z-index: 1;
  padding: 28px 34px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background: linear-gradient(125deg, rgba(13, 25, 49, 0.92), rgba(20, 38, 74, 0.86));
}

.ad-copy-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ad-pill {
  font-size: 12px;
  font-weight: 600;
  color: #bcd0ff;
  background: rgba(49, 95, 234, 0.28);
  border: 1px solid rgba(132, 166, 255, 0.35);
  padding: 4px 10px;
  border-radius: 999px;
}

.ad-index {
  font-size: 12px;
  font-weight: 600;
  color: rgba(226, 235, 255, 0.72);
  font-variant-numeric: tabular-nums;
}

.ad-title {
  margin: 14px 0 8px;
  font-size: 24px;
  font-weight: 750;
  line-height: 1.3;
  color: #fff;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.ad-desc {
  margin: 0;
  font-size: 14px;
  line-height: 1.6;
  color: rgba(225, 234, 249, 0.84);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.ad-copy-footer {
  margin-top: 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ad-stat {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: rgba(213, 224, 245, 0.8);
}

.ad-stat svg {
  width: 15px;
  height: 15px;
}

.ad-cta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 9px 18px;
  border-radius: 999px;
  background: #315fea;
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  transition: background-color 0.2s ease, transform 0.2s ease;
}

.ad-cta svg {
  width: 14px;
  height: 14px;
}

.ad-slide:hover .ad-cta {
  background: #4472ff;
  transform: translateX(2px);
}

/* 排序切换与刷新控件 */
.section-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.sort-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #e9eef7;
  border: 1px solid #dce3ef;
}

.sort-btn {
  border: none;
  background: transparent;
  color: #4c5a73;
  font-size: 13px;
  font-weight: 600;
  padding: 6px 14px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.sort-btn.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.refresh-videos-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid #cfdcfb;
  background: #fff;
  color: #254ecb;
  font-size: 13px;
  font-weight: 600;
  padding: 7px 14px;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.refresh-videos-btn svg {
  width: 14px;
  height: 14px;
}

.refresh-videos-btn:hover:not(:disabled) {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.refresh-videos-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

/* 视频网格 */
.video-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 22px;
  transition: opacity 0.2s ease;
}

.video-grid.is-refreshing {
  opacity: 0.55;
  pointer-events: none;
}

.bottom-refresh-bar {
  margin-top: 26px;
  display: flex;
  justify-content: center;
}

.bottom-refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 24px;
  border-radius: 999px;
  border: 1px solid #d5e0fa;
  background: #fff;
  color: #254ecb;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 4px 14px rgba(23, 34, 58, 0.05);
  transition: all 0.2s ease;
}

.bottom-refresh-btn svg {
  width: 15px;
  height: 15px;
}

.bottom-refresh-btn:hover:not(:disabled) {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
  transform: translateY(-1px);
  box-shadow: 0 8px 20px rgba(49, 95, 234, 0.22);
}

.bottom-refresh-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.video-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.video-card:hover,
.video-card:focus-visible {
  transform: translateY(-4px);
  border-color: #c2d2fa;
  box-shadow: 0 14px 28px rgba(23, 34, 58, 0.09);
  outline: none;
}

.thumb-wrap {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #17223a;
  overflow: hidden;
}

.thumbnail {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.35s ease;
}

.video-card:hover .thumbnail {
  transform: scale(1.05);
}

.thumb-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(12, 20, 38, 0.05) 35%, rgba(12, 20, 38, 0.52) 100%);
  display: grid;
  place-items: center;
  opacity: 0;
  transition: opacity 0.22s ease;
}

.video-card:hover .thumb-overlay {
  opacity: 1;
}

.play-badge {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: rgba(49, 95, 234, 0.92);
  color: #fff;
  display: grid;
  place-items: center;
  box-shadow: 0 8px 20px rgba(49, 95, 234, 0.42);
  transform: scale(0.9);
  transition: transform 0.22s ease;
}

.video-card:hover .play-badge {
  transform: scale(1);
}

.play-badge svg {
  width: 24px;
  height: 24px;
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
  background: rgba(12, 20, 38, 0.7);
  color: #f1f5ff;
  font-size: 11px;
  font-weight: 500;
  backdrop-filter: blur(4px);
}

.date-chip svg {
  width: 12px;
  height: 12px;
}

.card-body {
  padding: 14px 16px 15px;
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
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.9em;
  transition: color 0.18s ease;
}

.video-card:hover .video-title {
  color: #254ecb;
}

.video-desc {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: #6b7a99;
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-meta {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid #f0f3f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.uploader-info {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.uploader-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.uploader-name {
  font-size: 13px;
  color: #4c5a73;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.watch-hint {
  font-size: 12px;
  font-weight: 600;
  color: #315fea;
  opacity: 0;
  transform: translateX(-4px);
  transition: opacity 0.2s ease, transform 0.2s ease;
  flex-shrink: 0;
}

.video-card:hover .watch-hint {
  opacity: 1;
  transform: translateX(0);
}

/* 骨架屏与空状态 */
.skeleton-card {
  cursor: default;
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

.skeleton-meta {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.empty-state {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 36px 20px;
}

/* 响应式断点 */
@media (max-width: 1200px) {
  .video-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .nav-inner {
    flex-wrap: wrap;
    padding: 12px 18px;
  }

  .search-form {
    order: 3;
    max-width: 100%;
    flex-basis: 100%;
  }

  .main-content {
    padding: 18px 18px 42px;
  }

  .ad-slide {
    grid-template-columns: 1fr;
  }

  .ad-media {
    display: none;
  }

  .ad-copy {
    padding: 22px 24px;
  }

  .video-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
  }
}

@media (max-width: 560px) {
  .video-grid {
    grid-template-columns: 1fr;
  }

  .role-btn {
    display: none;
  }

  .user-nickname {
    display: none;
  }
}
</style>
