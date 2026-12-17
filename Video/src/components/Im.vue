<template>
  <div class="im-page">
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
          <span class="nav-page-title">私信中心</span>
          <span v-if="totalUnread > 0" class="nav-unread-pill">
            {{ totalUnread }} 条未读
          </span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goHome">
            <ArrowLeft />
            <span>返回首页</span>
          </button>
          <button type="button" class="nav-btn" @click="goProfile">
            个人中心
          </button>
        </div>
      </div>
    </header>

    <main class="messenger-wrap">
      <div class="messenger-shell">
        <!-- 左侧联系人列表 -->
        <aside class="contacts-sidebar">
          <div class="sidebar-header">
            <div class="sidebar-title-row">
              <h2>联系人</h2>
              <button
                type="button"
                class="icon-btn"
                title="刷新联系人与未读消息"
                :disabled="contactsLoading"
                @click="loadContacts(true)"
              >
                <Refresh :class="{ spinning: contactsLoading }" />
              </button>
            </div>

            <div class="search-box">
              <Search class="search-icon" />
              <input
                v-model.trim="searchKeyword"
                type="text"
                placeholder="搜索关注或粉丝..."
              />
            </div>

            <div class="filter-tabs" role="tablist">
              <button
                type="button"
                :class="['filter-tab', { active: relationFilter === 'all' }]"
                @click="relationFilter = 'all'"
              >
                全部
              </button>
              <button
                type="button"
                :class="['filter-tab', { active: relationFilter === 'mutual' }]"
                @click="relationFilter = 'mutual'"
              >
                互关
              </button>
              <button
                type="button"
                :class="['filter-tab', { active: relationFilter === 'following' }]"
                @click="relationFilter = 'following'"
              >
                我关注
              </button>
              <button
                type="button"
                :class="['filter-tab', { active: relationFilter === 'follower' }]"
                @click="relationFilter = 'follower'"
              >
                粉丝
              </button>
            </div>
          </div>

          <div v-if="contactsLoading && contacts.length === 0" class="contacts-skeleton">
            <el-skeleton :rows="5" animated />
          </div>

          <div v-else-if="filteredContacts.length === 0" class="contacts-empty">
            <el-empty
              :description="searchKeyword ? '未找到匹配的联系人' : '暂无可私信的关注或粉丝'"
              :image-size="64"
            />
          </div>

          <ul v-else class="contact-list">
            <li
              v-for="item in filteredContacts"
              :key="item.user.userId"
              :class="[
                'contact-item',
                { active: activeContact?.user?.userId === item.user.userId },
              ]"
              @click="selectContact(item)"
            >
              <div class="contact-avatar-wrap">
                <img
                  :src="item.user.avatar || defaultAvatar"
                  :alt="item.user.nickname"
                  class="contact-avatar"
                  @error="onAvatarError"
                />
                <span v-if="item.unreadCount > 0" class="unread-dot">
                  {{ item.unreadCount > 99 ? '99+' : item.unreadCount }}
                </span>
              </div>

              <div class="contact-body">
                <div class="contact-top">
                  <span class="contact-name">{{ item.user.nickname || item.user.username }}</span>
                  <span class="contact-time">
                    {{ formatShortTime(item.lastMessage?.time) }}
                  </span>
                </div>
                <div class="contact-bottom">
                  <span class="contact-preview">
                    {{
                      item.lastMessage?.content
                        ? (item.lastMessage.senderId === currentUser.userId ? '我：' : '') +
                          item.lastMessage.content
                        : '点击开始发送离线私信'
                    }}
                  </span>
                  <span :class="['rel-tag', relationTagClass(item)]">
                    {{ relationTagText(item) }}
                  </span>
                </div>
              </div>
            </li>
          </ul>
        </aside>

        <!-- 右侧会话区 -->
        <section class="chat-panel">
          <div v-if="!activeContact" class="chat-placeholder">
            <span class="placeholder-icon">
              <ChatDotRound />
            </span>
            <h3>选择一位关注的人或粉丝开始私信</h3>
            <p>消息会安全保存在云端，对方下次上线即可查看与回复。</p>
            <p class="placeholder-rule">
              规则说明：互关好友可无限畅聊；非互关用户在对方回复或互关前最多发送 3 条消息。
            </p>
          </div>

          <template v-else>
            <!-- 会话头部 -->
            <header class="chat-header">
              <div class="chat-peer">
                <img
                  :src="activeContact.user.avatar || defaultAvatar"
                  :alt="activeContact.user.nickname"
                  class="peer-avatar"
                  @error="onAvatarError"
                />
                <div class="peer-meta">
                  <div class="peer-name-row">
                    <h3>{{ activeContact.user.nickname || activeContact.user.username }}</h3>
                    <span :class="['rel-tag', relationTagClass(conversationState)]">
                      {{ relationTagText(conversationState) }}
                    </span>
                  </div>
                  <span class="peer-sub">@{{ activeContact.user.username }}</span>
                </div>
              </div>

              <div class="chat-header-actions">
                <button
                  v-if="!conversationState.iFollow"
                  type="button"
                  class="follow-btn primary"
                  :disabled="followBusy"
                  @click="handleFollowPeer"
                >
                  <Plus />
                  <span>{{ conversationState.followsMe ? '回关对方' : '关注对方' }}</span>
                </button>
                <button
                  v-else
                  type="button"
                  class="follow-btn muted"
                  :disabled="followBusy"
                  @click="handleUnfollowPeer"
                >
                  <Check />
                  <span>{{ conversationState.isMutual ? '已互关' : '已关注' }}</span>
                </button>

                <button
                  type="button"
                  class="icon-btn"
                  title="刷新当前会话"
                  :disabled="messagesLoading"
                  @click="loadConversation(activeContact.user.userId, false)"
                >
                  <Refresh :class="{ spinning: messagesLoading }" />
                </button>
              </div>
            </header>

            <!-- 发送权限/剩余条数提示条 -->
            <div :class="['quota-strip', quotaStripType]">
              <InfoFilled class="quota-icon" />
              <span>{{ quotaStripText }}</span>
            </div>

            <!-- 聊天记录区 -->
            <div ref="messagesBoxRef" class="messages-scroll">
              <div v-if="messagesLoading && messages.length === 0" class="messages-skeleton">
                <el-skeleton :rows="4" animated />
              </div>

              <div v-else-if="messages.length === 0" class="messages-empty">
                <p>你们还没有聊过天，发一条离线私信打个招呼吧。</p>
              </div>

              <div v-else class="messages-list">
                <div
                  v-for="msg in messages"
                  :key="msg.messageId"
                  :class="['msg-row', msg.senderId === currentUser.userId ? 'mine' : 'theirs']"
                >
                  <img
                    :src="
                      (msg.senderId === currentUser.userId
                        ? currentUser.avatar
                        : activeContact.user.avatar) || defaultAvatar
                    "
                    alt="头像"
                    class="msg-avatar"
                    @error="onAvatarError"
                  />
                  <div class="msg-content-wrap">
                    <div class="msg-bubble">{{ msg.content }}</div>
                    <div class="msg-meta">
                      <span>{{ formatDateTime(msg.time) }}</span>
                      <span
                        v-if="msg.senderId === currentUser.userId"
                        :class="['read-state', msg.status === 0 ? 'read' : 'unread']"
                      >
                        {{ msg.status === 0 ? '已读' : '未读' }}
                      </span>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <!-- 输入发送区 -->
            <form class="composer" @submit.prevent="handleSend">
              <textarea
                v-model="draft"
                class="composer-input"
                rows="3"
                maxlength="1000"
                :disabled="!conversationState.canSend || sending"
                :placeholder="
                  conversationState.canSend
                    ? '输入私信内容，支持离线接收（Ctrl + Enter 快捷发送）...'
                    : '已达到 3 条消息上限，等待对方回复或互关后可继续发送'
                "
                @keydown.ctrl.enter="handleSend"
              ></textarea>

              <div class="composer-footer">
                <span class="composer-hint">
                  <template v-if="conversationState.canSend">
                    {{ draft.length }} / 1000 · Ctrl + Enter 发送
                  </template>
                  <template v-else>
                    等待对方回复或回关后解除限制
                  </template>
                </span>

                <button
                  type="submit"
                  class="send-btn"
                  :disabled="!conversationState.canSend || sending || !draft.trim()"
                >
                  <Promotion />
                  <span>{{ sending ? '发送中...' : '发送私信' }}</span>
                </button>
              </div>
            </form>
          </template>
        </section>
      </div>
    </main>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  ChatDotRound,
  Check,
  InfoFilled,
  Plus,
  Promotion,
  Refresh,
  Search,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  getConversationService,
  getMessageContactsService,
  sendMessageService,
} from "@/api/message";
import { setFollowService, unFollowService } from "@/api/follow";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const currentUser = ref({});
const contacts = ref([]);
const contactsLoading = ref(true);
const searchKeyword = ref("");
const relationFilter = ref("all");

const activeContact = ref(null);
const messages = ref([]);
const messagesLoading = ref(false);
const messagesBoxRef = ref(null);

const conversationState = ref({
  iFollow: false,
  followsMe: false,
  isMutual: false,
  sentCount: 0,
  replyCount: 0,
  unlimited: false,
  remainingMessages: 3,
  canSend: true,
});

const draft = ref("");
const sending = ref(false);
const followBusy = ref(false);
let pollTimer = null;

const totalUnread = computed(() =>
  contacts.value.reduce((sum, c) => sum + (Number(c.unreadCount) || 0), 0)
);

const filteredContacts = computed(() => {
  const kw = searchKeyword.value.trim().toLowerCase();
  return contacts.value.filter((item) => {
    if (relationFilter.value === "mutual" && !item.isMutual) return false;
    if (relationFilter.value === "following" && !item.iFollow) return false;
    if (relationFilter.value === "follower" && !item.followsMe) return false;
    if (!kw) return true;
    const nick = (item.user?.nickname || "").toLowerCase();
    const uname = (item.user?.username || "").toLowerCase();
    return nick.includes(kw) || uname.includes(kw);
  });
});

const quotaStripType = computed(() => {
  if (conversationState.value.isMutual) return "success";
  if (conversationState.value.unlimited) return "info";
  if (conversationState.value.canSend) return "warning";
  return "danger";
});

const quotaStripText = computed(() => {
  const s = conversationState.value;
  if (s.isMutual) {
    return "互关好友，可无限制发送离线私信";
  }
  if (s.unlimited && s.replyCount > 0) {
    return "对方已回复你，已解除 3 条消息限制，可自由交流";
  }
  if (s.canSend) {
    return `非互关好友且对方暂未回复，当前还可发送 ${s.remainingMessages} 条消息（对方回复或互关后无限制）`;
  }
  return "已发送 3 条消息达到上限，等待对方回复或互关后即可继续发送";
});

function relationTagText(state) {
  if (state?.isMutual) return "互关";
  if (state?.iFollow) return "已关注";
  if (state?.followsMe) return "粉丝";
  return "消息";
}

function relationTagClass(state) {
  if (state?.isMutual) return "mutual";
  if (state?.iFollow) return "following";
  if (state?.followsMe) return "follower";
  return "other";
}

function formatDateTime(raw) {
  if (!raw) return "";
  const str = String(raw).replace("T", " ");
  return str.length >= 16 ? str.substring(5, 16) : str;
}

function formatShortTime(raw) {
  if (!raw) return "";
  const str = String(raw).replace("T", " ");
  return str.length >= 16 ? str.substring(5, 16) : str;
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

async function scrollToBottom() {
  await nextTick();
  if (messagesBoxRef.value) {
    messagesBoxRef.value.scrollTop = messagesBoxRef.value.scrollHeight;
  }
}

async function loadContacts(showLoading = false) {
  if (!currentUser.value.userId) {
    contactsLoading.value = false;
    return;
  }
  if (showLoading) contactsLoading.value = true;
  try {
    const res = await getMessageContactsService(currentUser.value.userId);
    if (res?.code === 0 && Array.isArray(res.data)) {
      contacts.value = res.data;
      if (activeContact.value?.user?.userId) {
        const updated = contacts.value.find(
          (c) => c.user.userId === activeContact.value.user.userId
        );
        if (updated) {
          activeContact.value = updated;
        }
      }
    }
  } finally {
    contactsLoading.value = false;
  }
}

async function loadConversation(targetId, autoScroll = true) {
  if (!currentUser.value.userId || !targetId) return;
  messagesLoading.value = true;
  try {
    const res = await getConversationService(currentUser.value.userId, targetId);
    if (res?.code === 0 && res.data) {
      const data = res.data;
      const prevLen = messages.value.length;
      messages.value = Array.isArray(data.messages) ? data.messages : [];
      conversationState.value = {
        iFollow: !!data.iFollow,
        followsMe: !!data.followsMe,
        isMutual: !!data.isMutual,
        sentCount: Number(data.sentCount) || 0,
        replyCount: Number(data.replyCount) || 0,
        unlimited: !!data.unlimited,
        remainingMessages: data.remainingMessages ?? 0,
        canSend: !!data.canSend,
      };

      const item = contacts.value.find((c) => c.user.userId === targetId);
      if (item) {
        item.unreadCount = 0;
        item.iFollow = conversationState.value.iFollow;
        item.followsMe = conversationState.value.followsMe;
        item.isMutual = conversationState.value.isMutual;
      }

      if (autoScroll || messages.value.length !== prevLen) {
        await scrollToBottom();
      }
    }
  } finally {
    messagesLoading.value = false;
  }
}

async function selectContact(item) {
  activeContact.value = item;
  draft.value = "";
  await loadConversation(item.user.userId, true);
}

async function handleSend() {
  if (!activeContact.value?.user?.userId || sending.value) return;
  const content = draft.value.trim();
  if (!content) {
    ElMessage.warning("请输入消息内容");
    return;
  }
  if (!conversationState.value.canSend) {
    ElMessage.warning("已达到 3 条消息上限，等待对方回复或互关后可继续发送");
    return;
  }

  sending.value = true;
  try {
    const targetId = activeContact.value.user.userId;
    const res = await sendMessageService({
      senderId: currentUser.value.userId,
      receiverId: targetId,
      content,
    });
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "发送失败");
      await loadConversation(targetId, false);
      return;
    }
    draft.value = "";
    await loadConversation(targetId, true);
    await loadContacts(false);
  } catch {
    ElMessage.error("发送失败，请检查后端服务是否已重启");
  } finally {
    sending.value = false;
  }
}

async function handleFollowPeer() {
  if (!activeContact.value?.user?.userId || followBusy.value) return;
  followBusy.value = true;
  try {
    const targetId = activeContact.value.user.userId;
    await setFollowService(currentUser.value.userId, targetId);
    ElMessage.success("关注成功");
    await loadConversation(targetId, false);
    await loadContacts(false);
  } finally {
    followBusy.value = false;
  }
}

async function handleUnfollowPeer() {
  if (!activeContact.value?.user?.userId || followBusy.value) return;
  followBusy.value = true;
  try {
    const targetId = activeContact.value.user.userId;
    await unFollowService(currentUser.value.userId, targetId);
    ElMessage.success("已取消关注");
    await loadConversation(targetId, false);
    await loadContacts(false);
  } finally {
    followBusy.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goProfile() {
  router.push("/PersonalInformation");
}

onMounted(async () => {
  const fromStore = userInfoStore.info;
  if (fromStore && fromStore.userId) {
    currentUser.value = fromStore;
  } else {
    const fromSession = sessionStorage.getItem("user");
    currentUser.value = fromSession ? JSON.parse(fromSession) : {};
  }

  await loadContacts(true);
  const queryTargetId = Number(route.query.targetId);
  const matchedTarget = queryTargetId
    ? contacts.value.find((c) => c.user?.userId === queryTargetId)
    : null;
  if (matchedTarget) {
    await selectContact(matchedTarget);
  } else if (contacts.value.length > 0) {
    await selectContact(contacts.value[0]);
  }

  // 轻量轮询同步新消息与未读数（无需 WebSocket 在线连接）
  pollTimer = setInterval(async () => {
    if (document.hidden || !currentUser.value.userId) return;
    await loadContacts(false);
    if (activeContact.value?.user?.userId) {
      await loadConversation(activeContact.value.user.userId, false);
    }
  }, 10000);
});

onBeforeUnmount(() => {
  if (pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
});
</script>

<style scoped>
.im-page,
.im-page * {
  box-sizing: border-box;
}

.im-page {
  min-height: 100vh;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
  display: flex;
  flex-direction: column;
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
  max-width: 1280px;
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

.nav-unread-pill {
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: #e14455;
  padding: 2px 9px;
  border-radius: 999px;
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

/* 主私信容器 */
.messenger-wrap {
  flex: 1;
  max-width: 1280px;
  width: 100%;
  margin: 0 auto;
  padding: 22px 24px 32px;
  display: flex;
}

.messenger-shell {
  flex: 1;
  min-height: calc(100vh - 118px);
  max-height: calc(100vh - 118px);
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 18px;
  box-shadow: 0 10px 30px rgba(23, 34, 58, 0.06);
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  overflow: hidden;
}

/* 左侧联系人 */
.contacts-sidebar {
  border-right: 1px solid #eef2f8;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #fbfcff;
}

.sidebar-header {
  padding: 16px 16px 12px;
  border-bottom: 1px solid #eef2f8;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sidebar-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sidebar-title-row h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 750;
}

.icon-btn {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  border: 1px solid #dce3ef;
  background: #fff;
  color: #4c5a73;
  cursor: pointer;
}

.icon-btn svg {
  width: 15px;
  height: 15px;
}

.icon-btn:hover:not(:disabled) {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f4f7ff;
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
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13.5px;
  color: #17223a;
}

.filter-tabs {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  background: #eef2f8;
}

.filter-tab {
  border: none;
  background: transparent;
  color: #5b6b88;
  font-size: 12.5px;
  font-weight: 600;
  padding: 6px 4px;
  border-radius: 8px;
  cursor: pointer;
}

.filter-tab.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.contacts-skeleton,
.contacts-empty {
  padding: 24px 16px;
}

.contact-list {
  list-style: none;
  margin: 0;
  padding: 8px;
  overflow-y: auto;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.contact-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 12px;
  border-radius: 12px;
  cursor: pointer;
  border: 1px solid transparent;
  transition: background-color 0.16s ease, border-color 0.16s ease;
}

.contact-item:hover {
  background: #f1f5fe;
}

.contact-item.active {
  background: #eaf0ff;
  border-color: #c8d8fc;
}

.contact-avatar-wrap {
  position: relative;
  flex-shrink: 0;
}

.contact-avatar {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  display: block;
}

.unread-dot {
  position: absolute;
  top: -4px;
  right: -4px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e14455;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: grid;
  place-items: center;
  border: 2px solid #fff;
}

.contact-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.contact-top,
.contact-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.contact-name {
  font-size: 14px;
  font-weight: 650;
  color: #17223a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.contact-time {
  font-size: 11.5px;
  color: #8b98b2;
  flex-shrink: 0;
}

.contact-preview {
  font-size: 12.5px;
  color: #6b7a99;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rel-tag {
  font-size: 11px;
  font-weight: 650;
  padding: 2px 7px;
  border-radius: 999px;
  flex-shrink: 0;
}

.rel-tag.mutual {
  color: #16794c;
  background: #eaf8f0;
}

.rel-tag.following {
  color: #254ecb;
  background: #eef3ff;
}

.rel-tag.follower {
  color: #8a5300;
  background: #fff6e5;
}

.rel-tag.other {
  color: #5b6b88;
  background: #eef2f8;
}

/* 右侧会话面板 */
.chat-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}

.chat-placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 32px;
  text-align: center;
  color: #64748b;
}

.placeholder-icon {
  width: 60px;
  height: 60px;
  border-radius: 18px;
  background: #eef3ff;
  color: #315fea;
  display: grid;
  place-items: center;
  margin-bottom: 14px;
}

.placeholder-icon svg {
  width: 30px;
  height: 30px;
}

.chat-placeholder h3 {
  margin: 0 0 8px;
  font-size: 18px;
  color: #17223a;
}

.chat-placeholder p {
  margin: 4px 0;
  font-size: 13.5px;
}

.placeholder-rule {
  margin-top: 10px !important;
  padding: 8px 14px;
  border-radius: 10px;
  background: #f5f7fb;
  color: #4c5a73;
}

.chat-header {
  padding: 14px 20px;
  border-bottom: 1px solid #eef2f8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}

.chat-peer {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.peer-avatar {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
}

.peer-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.peer-name-row h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.peer-sub {
  font-size: 12.5px;
  color: #7c8aa5;
}

.chat-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.follow-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 13px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
}

.follow-btn svg {
  width: 14px;
  height: 14px;
}

.follow-btn.primary {
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
}

.follow-btn.primary:hover:not(:disabled) {
  background: #254ecb;
}

.follow-btn.muted {
  border: 1px solid #dce3ef;
  background: #f5f7fb;
  color: #4c5a73;
}

/* 限制提示条 */
.quota-strip {
  padding: 9px 20px;
  font-size: 12.5px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 7px;
  border-bottom: 1px solid #eef2f8;
}

.quota-icon {
  width: 15px;
  height: 15px;
  flex-shrink: 0;
}

.quota-strip.success {
  background: #f0faf4;
  color: #16794c;
}

.quota-strip.info {
  background: #f2f6ff;
  color: #254ecb;
}

.quota-strip.warning {
  background: #fff9eb;
  color: #9a5b00;
}

.quota-strip.danger {
  background: #fff2f3;
  color: #c93b4b;
}

/* 消息滚动区 */
.messages-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px;
  background: #f8faff;
}

.messages-empty {
  height: 100%;
  display: grid;
  place-items: center;
  color: #8b98b2;
  font-size: 13.5px;
}

.messages-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  max-width: 78%;
}

.msg-row.mine {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.msg-row.theirs {
  align-self: flex-start;
}

.msg-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
  flex-shrink: 0;
}

.msg-content-wrap {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.msg-row.mine .msg-content-wrap {
  align-items: flex-end;
}

.msg-bubble {
  padding: 10px 14px;
  border-radius: 14px;
  font-size: 14px;
  line-height: 1.55;
  white-space: pre-wrap;
  word-break: break-word;
}

.msg-row.mine .msg-bubble {
  background: #315fea;
  color: #fff;
  border-top-right-radius: 4px;
}

.msg-row.theirs .msg-bubble {
  background: #fff;
  color: #17223a;
  border: 1px solid #e4eaf4;
  border-top-left-radius: 4px;
}

.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
  color: #8b98b2;
}

.read-state.read {
  color: #16794c;
}

.read-state.unread {
  color: #8b98b2;
}

/* 输入框 */
.composer {
  padding: 14px 20px 16px;
  border-top: 1px solid #eef2f8;
  background: #fff;
}

.composer-input {
  width: 100%;
  border: 1px solid #dce3ef;
  border-radius: 12px;
  background: #f8faff;
  padding: 10px 14px;
  font: inherit;
  font-size: 14px;
  color: #17223a;
  resize: none;
  outline: none;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.composer-input:focus {
  background: #fff;
  border-color: #315fea;
}

.composer-input:disabled {
  background: #f3f5f9;
  color: #94a3b8;
  cursor: not-allowed;
}

.composer-footer {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.composer-hint {
  font-size: 12px;
  color: #8b98b2;
}

.send-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 18px;
  border-radius: 10px;
  border: none;
  background: #315fea;
  color: #fff;
  font-size: 13.5px;
  font-weight: 650;
  cursor: pointer;
}

.send-btn svg {
  width: 15px;
  height: 15px;
}

.send-btn:hover:not(:disabled) {
  background: #254ecb;
}

.send-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

@media (max-width: 860px) {
  .messenger-shell {
    grid-template-columns: 1fr;
    max-height: none;
  }

  .contacts-sidebar {
    max-height: 280px;
    border-right: none;
    border-bottom: 1px solid #eef2f8;
  }

  .messages-scroll {
    min-height: 320px;
  }
}
</style>
