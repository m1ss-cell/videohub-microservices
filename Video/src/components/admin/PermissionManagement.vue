<template>
  <div class="admin-panel">
    <section class="table-card">
      <div class="card-toolbar">
        <div class="toolbar-title">
          <h2>用户权限配置</h2>
          <p>勾选开关并点击「保存权限」即可实时生效（含高清观看、免广告与彩色弹幕权限）。</p>
        </div>

        <div class="search-box">
          <Search class="search-icon" />
          <input
            v-model.trim="keyword"
            type="text"
            placeholder="搜索用户昵称或账号..."
          />
        </div>
      </div>

      <div v-if="loading" class="skeleton-wrap">
        <el-skeleton :rows="5" animated />
      </div>

      <div v-else-if="filteredUsers.length === 0" class="empty-wrap">
        <el-empty description="没有找到匹配的用户" />
      </div>

      <div v-else class="table-scroll">
        <table class="data-table">
          <thead>
            <tr>
              <th>用户</th>
              <th style="width: 180px; text-align: center">
                <div>高清视频观看权限</div>
                <small class="th-sub">开放 1080P HLS 高清流</small>
              </th>
              <th style="width: 170px; text-align: center">
                <div>免广告权限</div>
                <small class="th-sub">隐藏首页精选推广轮播</small>
              </th>
              <th style="width: 190px; text-align: center">
                <div>弹幕颜色配置权限</div>
                <small class="th-sub">支持发送自定义彩色弹幕</small>
              </th>
              <th style="width: 140px; text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in filteredUsers" :key="item.userId">
              <td>
                <div class="user-cell">
                  <img
                    :src="item.avatar || defaultAvatar"
                    :alt="item.nickname"
                    class="user-avatar"
                    @error="onAvatarError"
                  />
                  <div class="user-meta">
                    <span class="user-nick">{{ item.nickname || '未设置昵称' }}</span>
                    <small class="user-sub">@{{ item.username }}</small>
                  </div>
                </div>
              </td>
              <td class="switch-cell">
                <el-switch v-model="item.HDVideo" />
              </td>
              <td class="switch-cell">
                <el-switch v-model="item.adFree" />
              </td>
              <td class="switch-cell">
                <el-switch v-model="item.scrollingColor" />
              </td>
              <td class="action-cell">
                <button
                  type="button"
                  class="save-btn"
                  :disabled="savingId === item.userId"
                  @click="updatePermissions(item)"
                >
                  {{ savingId === item.userId ? '保存中...' : '保存权限' }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { Search } from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  addPermissions,
  deletePermissions,
  getAllUserService,
  userGetByUserId,
} from "@/api/user";

const userInfoStore = useUserInfoStore();
const users = ref([]);
const loading = ref(true);
const keyword = ref("");
const savingId = ref(null);

const filteredUsers = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) return users.value;
  return users.value.filter(
    (u) =>
      (u.nickname || "").toLowerCase().includes(kw) ||
      (u.username || "").toLowerCase().includes(kw)
  );
});

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

async function updatePermissions(targetUser) {
  savingId.value = targetUser.userId;
  try {
    const result = await userGetByUserId(targetUser.userId);
    const currentList = Array.isArray(result?.data?.permissionList)
      ? result.data.permissionList.map(Number)
      : [];

    const nextList = [];
    if (targetUser.HDVideo) nextList.push(1);
    if (targetUser.adFree) nextList.push(2);
    if (targetUser.scrollingColor) nextList.push(3);

    const tasks = [];
    for (const pid of [1, 2, 3]) {
      const had = currentList.includes(pid);
      const wants = nextList.includes(pid);
      if (had && !wants) {
        tasks.push(deletePermissions(targetUser.userId, pid));
      } else if (!had && wants) {
        tasks.push(addPermissions(targetUser.userId, pid));
      }
    }

    await Promise.all(tasks);
    targetUser.permissionList = nextList;
    if (userInfoStore.info?.userId === targetUser.userId) {
      userInfoStore.setInfo({
        ...userInfoStore.info,
        permissionList: nextList,
      });
    }
    ElMessage.success(`已更新 ${targetUser.nickname || targetUser.username} 的权限并实时生效`);
  } catch (e) {
    ElMessage.error("保存权限失败，请稍后重试");
  } finally {
    savingId.value = null;
  }
}

onMounted(async () => {
  try {
    const result = await getAllUserService();
    const rawList = Array.isArray(result?.data) ? result.data : [];
    users.value = rawList.map((u) => {
      const perms = Array.isArray(u.permissionList) ? u.permissionList.map(Number) : [];
      return {
        ...u,
        permissionList: perms,
        HDVideo: perms.includes(1),
        adFree: perms.includes(2),
        scrollingColor: perms.includes(3),
      };
    });
  } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
.table-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
  overflow: hidden;
}

.card-toolbar {
  padding: 18px 20px;
  border-bottom: 1px solid #eef2f8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.toolbar-title h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  color: #17223a;
}

.toolbar-title p {
  margin: 4px 0 0;
  font-size: 13px;
  color: #7c8aa5;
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

.th-sub {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  font-weight: 500;
  color: #8c9ab5;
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

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
}

.user-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.user-nick {
  font-weight: 650;
  color: #17223a;
}

.user-sub {
  font-size: 12px;
  color: #7c8aa5;
}

.switch-cell {
  text-align: center;
}

.action-cell {
  text-align: right;
}

.save-btn {
  padding: 7px 14px;
  border-radius: 8px;
  border: 1px solid #315fea;
  background: #315fea;
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.18s ease;
}

.save-btn:hover:not(:disabled) {
  background: #254ecb;
}

.save-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
