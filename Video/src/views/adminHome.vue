<template>
  <div class="admin-shell">
    <!-- 左侧深色管理侧边栏 -->
    <aside class="admin-sidebar">
      <div class="sidebar-top">
        <div class="brand" @click="goSection('/adminHome/CommunityManagement')">
          <span class="brand-mark" aria-hidden="true">
            <CaretRight />
          </span>
          <div class="brand-text">
            <strong>VideoHub</strong>
            <span>管理控制台</span>
          </div>
        </div>

        <nav class="sidebar-nav" aria-label="管理员菜单">
          <button
            v-for="item in menuItems"
            :key="item.path"
            type="button"
            :class="['nav-item', { active: isActive(item.path) }]"
            @click="goSection(item.path)"
          >
            <component :is="item.icon" class="nav-icon" aria-hidden="true" />
            <div class="nav-meta">
              <span class="nav-label">{{ item.label }}</span>
              <small class="nav-desc">{{ item.desc }}</small>
            </div>
          </button>
        </nav>
      </div>

      <div class="sidebar-footer">
        <div class="admin-profile">
          <img
            :src="user.avatar || defaultAvatar"
            alt="管理员头像"
            class="admin-avatar"
            @error="onAvatarError"
          />
          <div class="admin-info">
            <strong class="admin-name">{{ user.nickname || '平台管理员' }}</strong>
            <span class="admin-role">平台管理员</span>
          </div>
        </div>

        <div class="footer-actions">
          <button type="button" class="footer-btn" @click="goHome">
            <House />
            <span>前台首页</span>
          </button>
          <button type="button" class="footer-btn danger" @click="logout">
            <SwitchButton />
            <span>退出</span>
          </button>
        </div>
      </div>
    </aside>

    <!-- 右侧主工作区 -->
    <div class="admin-main">
      <header class="admin-topbar">
        <div class="topbar-left">
          <span class="breadcrumb-root">管理后台</span>
          <span class="breadcrumb-sep">/</span>
          <h1 class="topbar-title">{{ currentMenu.label }}</h1>
        </div>

        <div class="topbar-right">
          <span class="greeting-text">欢迎，{{ user.nickname || '管理员' }}</span>
          <span class="status-dot-pill">
            <span class="dot"></span>
            <span>系统运行正常</span>
          </span>
        </div>
      </header>

      <main class="admin-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  CaretRight,
  ChatDotSquare,
  House,
  Key,
  SwitchButton,
  User,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import { userLogoutService } from "@/api/user";

const route = useRoute();
const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});

const menuItems = [
  {
    path: "/adminHome/CommunityManagement",
    label: "社区管理",
    desc: "评论与弹幕内容审核",
    icon: ChatDotSquare,
  },
  {
    path: "/adminHome/user",
    label: "用户管理",
    desc: "账号冻结、解冻与密码重置",
    icon: User,
  },
  {
    path: "/adminHome/permission",
    label: "权限管理",
    desc: "高清、免广告与弹幕色彩配置",
    icon: Key,
  },
];

const currentMenu = computed(
  () => menuItems.find((item) => route.path === item.path) || menuItems[0]
);

function isActive(path) {
  return route.path === path;
}

function goSection(path) {
  if (route.path !== path) {
    router.push(path);
  }
}

function goHome() {
  router.push("/home");
}

async function logout() {
  try {
    await userLogoutService();
  } catch {
    // 忽略登出网络异常
  }
  userInfoStore.removeInfo();
  sessionStorage.removeItem("user");
  router.push("/adminLogin");
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

onMounted(() => {
  const info = userInfoStore.info || {};
  if (!info.userId || info.roleId !== 4) {
    ElMessage.warning("请先使用平台管理员账号登录");
    router.replace("/adminLogin");
    return;
  }
  user.value = info;
});
</script>

<style scoped>
.admin-shell,
.admin-shell * {
  box-sizing: border-box;
}

.admin-shell {
  min-height: 100vh;
  display: flex;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

/* 左侧边栏 */
.admin-sidebar {
  width: 256px;
  flex-shrink: 0;
  background: linear-gradient(180deg, #0b1426 0%, #111f3d 100%);
  color: #e6eefc;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 20px 16px;
  position: sticky;
  top: 0;
  height: 100vh;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 4px 8px 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  cursor: pointer;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
  box-shadow: 0 4px 12px rgba(49, 95, 234, 0.35);
}

.brand-mark svg {
  width: 21px;
  height: 21px;
}

.brand-text {
  display: flex;
  flex-direction: column;
}

.brand-text strong {
  font-size: 17px;
  font-weight: 750;
  color: #fff;
  letter-spacing: -0.02em;
}

.brand-text span {
  font-size: 11.5px;
  color: #96add6;
}

.sidebar-nav {
  margin-top: 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.nav-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 13px;
  border-radius: 12px;
  border: 1px solid transparent;
  background: transparent;
  color: #b7c6e4;
  text-align: left;
  cursor: pointer;
  transition: all 0.18s ease;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.07);
  color: #fff;
}

.nav-item.active {
  background: rgba(49, 95, 234, 0.28);
  border-color: rgba(112, 152, 255, 0.35);
  color: #fff;
}

.nav-icon {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  color: #82a7ff;
}

.nav-item.active .nav-icon {
  color: #fff;
}

.nav-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.nav-label {
  font-size: 14px;
  font-weight: 650;
}

.nav-desc {
  font-size: 11.5px;
  color: #8ea3c9;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.nav-item.active .nav-desc {
  color: rgba(232, 240, 255, 0.85);
}

/* 侧栏底部管理员名片 */
.sidebar-footer {
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.admin-profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px;
}

.admin-avatar {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  object-fit: cover;
  border: 2px solid rgba(255, 255, 255, 0.22);
  flex-shrink: 0;
}

.admin-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.admin-name {
  font-size: 13.5px;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.admin-role {
  font-size: 11.5px;
  color: #93a9d4;
}

.footer-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.footer-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  background: rgba(255, 255, 255, 0.06);
  color: #d6e2f8;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;
}

.footer-btn svg {
  width: 14px;
  height: 14px;
}

.footer-btn:hover {
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
}

.footer-btn.danger:hover {
  background: rgba(225, 68, 85, 0.24);
  border-color: rgba(244, 114, 128, 0.45);
  color: #ffd5da;
}

/* 右侧主区 */
.admin-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.admin-topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid #e3e9f4;
  padding: 14px 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.breadcrumb-root {
  font-size: 13.5px;
  color: #7c8aa5;
  font-weight: 600;
}

.breadcrumb-sep {
  color: #cbd5e1;
}

.topbar-title {
  margin: 0;
  font-size: 17px;
  font-weight: 750;
  color: #17223a;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.greeting-text {
  font-size: 13.5px;
  color: #5b6b88;
  font-weight: 600;
}

.status-dot-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #16794c;
  background: #eaf8f0;
  border: 1px solid #c7ecd7;
  padding: 4px 10px;
  border-radius: 999px;
}

.status-dot-pill .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #22c55e;
}

.admin-content {
  padding: 24px 28px 48px;
  flex: 1;
}

@media (max-width: 900px) {
  .admin-shell {
    flex-direction: column;
  }

  .admin-sidebar {
    width: 100%;
    height: auto;
    position: static;
  }

  .sidebar-nav {
    flex-direction: row;
    overflow-x: auto;
  }

  .nav-desc {
    display: none;
  }

  .admin-content {
    padding: 18px 16px 36px;
  }
}
</style>
