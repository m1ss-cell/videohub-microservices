<template>
  <div class="admin-panel">
    <!-- 顶部指标概览 -->
    <section class="kpi-grid">
      <div class="kpi-card">
        <span class="kpi-label">平台用户总数</span>
        <strong class="kpi-value">{{ loading ? '--' : users.length }}</strong>
      </div>
      <div class="kpi-card">
        <span class="kpi-label">状态正常</span>
        <strong class="kpi-value green">{{ loading ? '--' : activeCount }}</strong>
      </div>
      <div class="kpi-card">
        <span class="kpi-label">已冻结账号</span>
        <strong class="kpi-value red">{{ loading ? '--' : frozenCount }}</strong>
      </div>
    </section>

    <!-- 用户列表卡片 -->
    <section class="table-card">
      <div class="card-toolbar">
        <div class="status-switch" role="group">
          <button
            type="button"
            :class="['tab-btn', { active: statusFilter === 'all' }]"
            @click="statusFilter = 'all'"
          >
            全部 ({{ users.length }})
          </button>
          <button
            type="button"
            :class="['tab-btn', { active: statusFilter === 'active' }]"
            @click="statusFilter = 'active'"
          >
            正常 ({{ activeCount }})
          </button>
          <button
            type="button"
            :class="['tab-btn', { active: statusFilter === 'frozen' }]"
            @click="statusFilter = 'frozen'"
          >
            已冻结 ({{ frozenCount }})
          </button>
        </div>

        <div class="search-box">
          <Search class="search-icon" />
          <input
            v-model.trim="keyword"
            type="text"
            placeholder="搜索用户名或昵称..."
          />
        </div>
      </div>

      <div v-if="loading" class="skeleton-wrap">
        <el-skeleton :rows="5" animated />
      </div>

      <div v-else-if="filteredUsers.length === 0" class="empty-wrap">
        <el-empty description="没有符合条件的用户" />
      </div>

      <div v-else class="table-scroll">
        <table class="data-table">
          <thead>
            <tr>
              <th style="width: 68px">序号</th>
              <th>用户信息</th>
              <th style="width: 150px">登录账号</th>
              <th style="width: 120px">角色</th>
              <th style="width: 110px">状态</th>
              <th style="width: 210px; text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in filteredUsers" :key="item.userId || index">
              <td class="num-cell">{{ index + 1 }}</td>
              <td>
                <div class="user-cell">
                  <img
                    :src="item.avatar || defaultAvatar"
                    :alt="item.nickname"
                    class="user-avatar"
                    @error="onAvatarError"
                  />
                  <span class="user-nick">{{ item.nickname || '未设置昵称' }}</span>
                </div>
              </td>
              <td class="mono-cell">{{ item.username }}</td>
              <td>
                <span class="role-badge">{{ getRoleLabel(item.roleId) }}</span>
              </td>
              <td>
                <span :class="['status-pill', item.status === 0 ? 'normal' : 'frozen']">
                  {{ item.status === 0 ? '正常' : '已冻结' }}
                </span>
              </td>
              <td class="action-cell">
                <button
                  type="button"
                  class="op-btn neutral"
                  :disabled="busyId === item.userId"
                  @click="resetPassword(item)"
                >
                  重置密码
                </button>
                <button
                  v-if="item.status === 0"
                  type="button"
                  class="op-btn danger"
                  :disabled="busyId === item.userId"
                  @click="frozen(item)"
                >
                  冻结
                </button>
                <button
                  v-else
                  type="button"
                  class="op-btn success"
                  :disabled="busyId === item.userId"
                  @click="thaw(item)"
                >
                  解冻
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
import { ElMessage, ElMessageBox } from "element-plus";
import { Search } from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import {
  frozenUserService,
  getAllUserService,
  resetPwdService,
  thawUserService,
} from "@/api/user";

const users = ref([]);
const loading = ref(true);
const statusFilter = ref("all");
const keyword = ref("");
const busyId = ref(null);

const activeCount = computed(() => users.value.filter((u) => u.status === 0).length);
const frozenCount = computed(() => users.value.filter((u) => u.status !== 0).length);

const filteredUsers = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return users.value.filter((u) => {
    if (statusFilter.value === "active" && u.status !== 0) return false;
    if (statusFilter.value === "frozen" && u.status === 0) return false;
    if (!kw) return true;
    return (
      (u.username || "").toLowerCase().includes(kw) ||
      (u.nickname || "").toLowerCase().includes(kw)
    );
  });
});

function getRoleLabel(roleId) {
  if (roleId === 3) return "广告主";
  if (roleId === 4) return "平台管理员";
  return "普通用户";
}

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

async function resetPassword(item) {
  busyId.value = item.userId;
  try {
    const res = await resetPwdService({ username: item.username });
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "重置密码失败");
      return;
    }
    const tempPwd = res?.data?.temporaryPassword;
    if (tempPwd) {
      await ElMessageBox.alert(
        `已为 ${item.nickname || item.username} 生成一次性随机临时密码：\n\n${tempPwd}\n\n请安全转交给该用户，并提醒其登录后立即修改密码。`,
        "密码重置成功",
        {
          confirmButtonText: "我已记录",
          type: "success",
        }
      );
    } else {
      ElMessage.success(`已重置 ${item.nickname || item.username} 的密码`);
    }
  } finally {
    busyId.value = null;
  }
}

async function frozen(item) {
  busyId.value = item.userId;
  try {
    await frozenUserService(item.userId);
    item.status = 1;
    ElMessage.success("冻结该用户成功");
  } finally {
    busyId.value = null;
  }
}

async function thaw(item) {
  busyId.value = item.userId;
  try {
    await thawUserService(item.userId);
    item.status = 0;
    ElMessage.success("解冻该用户成功");
  } finally {
    busyId.value = null;
  }
}

onMounted(async () => {
  try {
    const result = await getAllUserService();
    users.value = Array.isArray(result?.data) ? result.data : [];
  } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
.admin-panel {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 240px));
  gap: 16px;
}

.kpi-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 14px;
  padding: 18px 20px;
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
  font-size: 26px;
  font-weight: 750;
  color: #17223a;
  font-variant-numeric: tabular-nums;
}

.kpi-value.green {
  color: #16794c;
}

.kpi-value.red {
  color: #c93b4b;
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

.status-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #eef2f8;
}

.tab-btn {
  border: none;
  background: transparent;
  color: #4c5a73;
  font-size: 13px;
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

.data-table td {
  padding: 13px 20px;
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

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
}

.user-nick {
  font-weight: 650;
  color: #17223a;
}

.mono-cell {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 13.5px;
  color: #4c5a73;
}

.role-badge {
  display: inline-block;
  font-size: 12px;
  font-weight: 600;
  color: #254ecb;
  background: #eef3ff;
  padding: 3px 10px;
  border-radius: 999px;
}

.status-pill {
  display: inline-block;
  font-size: 12px;
  font-weight: 650;
  padding: 3px 10px;
  border-radius: 999px;
}

.status-pill.normal {
  color: #16794c;
  background: #eaf8f0;
  border: 1px solid #c7ecd7;
}

.status-pill.frozen {
  color: #c93b4b;
  background: #fff2f3;
  border: 1px solid #f7cdd2;
}

.action-cell {
  text-align: right;
  white-space: nowrap;
}

.op-btn {
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  margin-left: 8px;
  transition: all 0.18s ease;
}

.op-btn.neutral {
  border: 1px solid #dce3ef;
  background: #fff;
  color: #3f4f6b;
}

.op-btn.neutral:hover:not(:disabled) {
  border-color: #b8c9f9;
  color: #254ecb;
  background: #f4f7ff;
}

.op-btn.danger {
  border: 1px solid #f7cdd2;
  background: #fff2f3;
  color: #c93b4b;
}

.op-btn.danger:hover:not(:disabled) {
  background: #e14455;
  border-color: #e14455;
  color: #fff;
}

.op-btn.success {
  border: 1px solid #b9e8ce;
  background: #eaf8f0;
  color: #16794c;
}

.op-btn.success:hover:not(:disabled) {
  background: #16794c;
  border-color: #16794c;
  color: #fff;
}

.op-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
