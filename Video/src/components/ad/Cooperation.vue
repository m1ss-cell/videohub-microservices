<template>
  <div class="coop-page">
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
          <span class="nav-page-title">商业合作平台</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goBackHub">
            <ArrowLeft />
            <span>{{ currentUser.roleId === 3 ? '返回广告中心' : '返回创作中心' }}</span>
          </button>
          <button type="button" class="nav-btn" @click="openMessenger()">
            <ChatDotRound />
            <span>私信中心</span>
          </button>
          <button type="button" class="nav-btn" @click="goHome">
            首页
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <!-- 头部说明横幅 -->
      <section class="hero-card">
        <div class="hero-text">
          <span class="hero-pill">Commercial Collaboration</span>
          <h1>广告主与创作者商业合作平台</h1>
          <p>
            基于平台真实创作者数据精准匹配合作对象，发起合作申请后将实时落库并自动向对方发送站内私信通知。
          </p>
        </div>

        <div class="hero-stats">
          <div class="stat-box">
            <span class="stat-label">可合作创作者</span>
            <strong class="stat-val">{{ loading ? '--' : creators.length }}</strong>
          </div>
          <div class="stat-box">
            <span class="stat-label">我发起的合作</span>
            <strong class="stat-val">{{ loading ? '--' : sentRequests.length }}</strong>
          </div>
          <div class="stat-box">
            <span class="stat-label">收到的邀约</span>
            <strong class="stat-val">{{ loading ? '--' : receivedRequests.length }}</strong>
          </div>
        </div>
      </section>

      <!-- 上半区：选择真实创作者 + 配置合作方案 -->
      <div class="workspace-grid">
        <!-- 左侧：真实创作者列表 -->
        <section class="panel-card creators-panel">
          <div class="panel-head">
            <div>
              <h2>1. 选择合作创作者</h2>
              <p class="panel-sub">实时拉取平台真实创作者及其作品播放与粉丝数据</p>
            </div>
            <div class="search-box">
              <Search class="search-icon" />
              <input
                v-model.trim="creatorKeyword"
                type="text"
                placeholder="搜索昵称、账号或领域..."
              />
            </div>
          </div>

          <div v-if="loading" class="skeleton-box">
            <el-skeleton :rows="5" animated />
          </div>

          <div v-else-if="filteredCreators.length === 0" class="empty-box">
            <el-empty description="暂无匹配的创作者" :image-size="72" />
          </div>

          <div v-else class="creator-list">
            <article
              v-for="creator in filteredCreators"
              :key="creator.userId"
              :class="[
                'creator-card',
                { selected: form.targetUserId === creator.userId },
              ]"
              @click="selectCreator(creator)"
            >
              <img
                :src="creator.avatar || defaultAvatar"
                :alt="creator.nickname"
                class="creator-avatar"
                @error="onAvatarError"
              />
              <div class="creator-info">
                <div class="creator-title-row">
                  <span class="creator-name">{{ creator.nickname || creator.username }}</span>
                  <span class="creator-cat">{{ creator.mainCategory || '综合' }}</span>
                </div>
                <div class="creator-handle">@{{ creator.username }}</div>
                <div class="creator-metrics">
                  <span>作品 {{ Number(creator.videoCount || 0) }}</span>
                  <span>·</span>
                  <span>粉丝 {{ Number(creator.followerCount || 0) }}</span>
                  <span>·</span>
                  <span>累计播放 {{ Number(creator.totalViews || 0).toLocaleString('zh-CN') }}</span>
                </div>
              </div>
              <span class="select-indicator">
                {{ form.targetUserId === creator.userId ? '已选' : '选择' }}
              </span>
            </article>
          </div>
        </section>

        <!-- 右侧：合作方式与沟通渠道表单 -->
        <section class="panel-card proposal-panel">
          <div class="panel-head">
            <div>
              <h2>2. 配置合作方式与沟通渠道</h2>
              <p class="panel-sub">提交后将写入合作记录并自动向创作者发送站内私信</p>
            </div>
          </div>

          <form class="proposal-form" @submit.prevent="openConfirmModal">
            <div class="field-group">
              <label>当前选定创作者 <span class="req">*</span></label>
              <select v-model="form.targetUserId" class="form-control">
                <option :value="null" disabled>请选择需要合作的内容创作者...</option>
                <option
                  v-for="creator in creators"
                  :key="creator.userId"
                  :value="creator.userId"
                >
                  {{ creator.nickname || creator.username }}（@{{ creator.username }} · {{ creator.mainCategory || '综合' }} · {{ creator.videoCount || 0 }} 个作品）
                </option>
              </select>
            </div>

            <div class="field-group">
              <label>合作方式 <span class="req">*</span></label>
              <div class="type-grid">
                <button
                  v-for="item in cooperationTypes"
                  :key="item.code"
                  type="button"
                  :class="['type-pill', { active: form.cooperationType === item.code }]"
                  @click="form.cooperationType = item.code"
                >
                  <span class="type-title">{{ item.label }}</span>
                  <small class="type-desc">{{ item.desc }}</small>
                </button>
              </div>
            </div>

            <div class="field-row">
              <div class="field-group">
                <label for="coop-subject">合作项目主题 <span class="req">*</span></label>
                <input
                  id="coop-subject"
                  v-model.trim="form.subject"
                  type="text"
                  maxlength="200"
                  class="form-control"
                  placeholder="例如：春季新品测评定制视频合作"
                />
              </div>

              <div class="field-group budget-field">
                <label for="coop-budget">意向预算（元，选填）</label>
                <input
                  id="coop-budget"
                  v-model="form.budgetInput"
                  type="number"
                  min="0"
                  step="100"
                  class="form-control"
                  placeholder="例如：5000"
                />
              </div>
            </div>

            <div class="field-group">
              <label>偏好沟通渠道 <span class="req">*</span></label>
              <div class="channel-grid">
                <button
                  v-for="ch in contactMethods"
                  :key="ch.code"
                  type="button"
                  :class="['channel-btn', { active: form.contactMethod === ch.code }]"
                  @click="selectChannel(ch.code)"
                >
                  <ChatDotRound v-if="ch.code === 'MESSAGE'" />
                  <Phone v-else-if="ch.code === 'PHONE'" />
                  <MessageIcon v-else-if="ch.code === 'EMAIL'" />
                  <Iphone v-else />
                  <span>{{ ch.label }}</span>
                </button>
              </div>
            </div>

            <div v-if="form.contactMethod !== 'MESSAGE'" class="field-group">
              <label for="coop-contact-info">
                {{ contactInputLabel }} <span class="req">*</span>
              </label>
              <input
                id="coop-contact-info"
                v-model.trim="form.contactInfo"
                type="text"
                maxlength="255"
                class="form-control"
                :placeholder="contactInputPlaceholder"
              />
            </div>

            <div class="field-group">
              <label for="coop-detail">合作需求说明 <span class="req">*</span></label>
              <textarea
                id="coop-detail"
                v-model.trim="form.detail"
                rows="4"
                maxlength="1000"
                class="form-control textarea"
                placeholder="请描述品牌背景、推广诉求、期望排期与交付要求..."
              ></textarea>
              <span class="char-hint">{{ form.detail.length }} / 1000</span>
            </div>

            <div class="submit-bar">
              <span class="auto-pm-tip">
                提交后系统将自动发送站内私信给选定创作者
              </span>
              <button type="submit" class="primary-submit-btn" :disabled="submitting">
                <Promotion />
                <span>{{ submitting ? '正在发起...' : '确认发起商业合作' }}</span>
              </button>
            </div>
          </form>
        </section>
      </div>

      <!-- 下半区：真实商业合作记录列表（我发起的 / 我收到的邀约） -->
      <section class="panel-card records-card">
        <div class="records-toolbar">
          <div class="tab-group" role="tablist">
            <button
              type="button"
              :class="['record-tab', { active: activeTab === 'sent' }]"
              @click="activeTab = 'sent'"
            >
              <span>我发起的合作</span>
              <span class="tab-count">{{ sentRequests.length }}</span>
            </button>
            <button
              type="button"
              :class="['record-tab', { active: activeTab === 'received' }]"
              @click="activeTab = 'received'"
            >
              <span>我收到的合作邀约</span>
              <span :class="['tab-count', { highlight: pendingReceivedCount > 0 }]">
                {{ receivedRequests.length }}
              </span>
            </button>
          </div>

          <button
            type="button"
            class="refresh-btn"
            :disabled="recordsLoading"
            @click="loadMyRequests"
          >
            <Refresh :class="{ spinning: recordsLoading }" />
            <span>刷新记录</span>
          </button>
        </div>

        <div v-if="recordsLoading" class="skeleton-box">
          <el-skeleton :rows="4" animated />
        </div>

        <div v-else-if="displayedRequests.length === 0" class="empty-box">
          <el-empty
            :description="
              activeTab === 'sent'
                ? '你还没有发起过商业合作申请，在上方选择创作者即可发起'
                : '暂时还没有收到商业合作邀约'
            "
            :image-size="72"
          />
        </div>

        <div v-else class="table-wrap">
          <table class="records-table">
            <thead>
              <tr>
                <th>{{ activeTab === 'sent' ? '合作创作者' : '合作发起方' }}</th>
                <th>合作主题与方式</th>
                <th>意向预算</th>
                <th>沟通渠道</th>
                <th>状态</th>
                <th>发起时间</th>
                <th style="text-align: right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="req in displayedRequests" :key="req.requestId">
                <td>
                  <div class="peer-cell">
                    <img
                      :src="
                        (activeTab === 'sent' ? req.targetAvatar : req.initiatorAvatar) ||
                        defaultAvatar
                      "
                      alt="头像"
                      class="peer-avatar"
                      @error="onAvatarError"
                    />
                    <div class="peer-meta">
                      <span class="peer-nick">
                        {{
                          activeTab === 'sent'
                            ? req.targetNickname || req.targetUsername
                            : req.initiatorNickname || req.initiatorUsername
                        }}
                      </span>
                      <small class="peer-handle">
                        @{{
                          activeTab === 'sent' ? req.targetUsername : req.initiatorUsername
                        }}
                      </small>
                    </div>
                  </div>
                </td>

                <td>
                  <div class="subject-cell">
                    <div class="subject-line">
                      <span class="type-tag">{{ req.cooperationType }}</span>
                      <strong>{{ req.subject }}</strong>
                    </div>
                    <p class="detail-line" :title="req.detail">{{ req.detail }}</p>
                    <p v-if="req.replyNote" class="reply-line">
                      回应备注：{{ req.replyNote }}
                    </p>
                  </div>
                </td>

                <td class="budget-cell">
                  {{ req.budget != null ? `¥${Number(req.budget).toLocaleString('zh-CN')}` : '面议' }}
                </td>

                <td>
                  <div class="contact-cell">
                    <span>{{ formatContactMethod(req.contactMethod) }}</span>
                    <small v-if="req.contactInfo">{{ req.contactInfo }}</small>
                  </div>
                </td>

                <td>
                  <span :class="['status-badge', statusClass(req.status)]">
                    {{ formatStatus(req.status) }}
                  </span>
                </td>

                <td class="time-cell">{{ formatDateTime(req.createTime) }}</td>

                <td class="ops-cell">
                  <button
                    type="button"
                    class="op-btn chat"
                    @click="
                      openMessenger(
                        activeTab === 'sent' ? req.targetUserId : req.initiatorId
                      )
                    "
                  >
                    发私信
                  </button>

                  <template v-if="activeTab === 'received' && req.status === 'PENDING'">
                    <button
                      type="button"
                      class="op-btn accept"
                      :disabled="actionBusyId === req.requestId"
                      @click="openReplyModal(req, 'ACCEPTED')"
                    >
                      接受合作
                    </button>
                    <button
                      type="button"
                      class="op-btn reject"
                      :disabled="actionBusyId === req.requestId"
                      @click="openReplyModal(req, 'REJECTED')"
                    >
                      婉拒
                    </button>
                  </template>

                  <button
                    v-if="activeTab === 'sent' && req.status === 'PENDING'"
                    type="button"
                    class="op-btn cancel"
                    :disabled="actionBusyId === req.requestId"
                    @click="handleCancelRequest(req)"
                  >
                    撤回
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </main>

    <!-- 发起合作二次确认弹窗 -->
    <el-dialog
      v-model="confirmDialogVisible"
      title="确认发起商业合作申请"
      width="480px"
      :close-on-click-modal="false"
    >
      <div class="confirm-summary">
        <div class="summary-row">
          <span class="s-label">合作创作者</span>
          <strong>{{ selectedCreator?.nickname || selectedCreator?.username }}</strong>
        </div>
        <div class="summary-row">
          <span class="s-label">合作方式</span>
          <strong>{{ form.cooperationType }}</strong>
        </div>
        <div class="summary-row">
          <span class="s-label">合作主题</span>
          <strong>{{ form.subject }}</strong>
        </div>
        <div class="summary-row">
          <span class="s-label">意向预算</span>
          <strong>{{ form.budgetInput ? `¥${Number(form.budgetInput).toLocaleString('zh-CN')}` : '面议' }}</strong>
        </div>
        <div class="summary-row">
          <span class="s-label">沟通渠道</span>
          <strong>
            {{ formatContactMethod(form.contactMethod) }}
            <template v-if="form.contactInfo">（{{ form.contactInfo }}）</template>
          </strong>
        </div>
        <div class="summary-note">
          确认后，该合作申请将写入数据库，并自动向「{{ selectedCreator?.nickname || selectedCreator?.username }}」发送一条包含上述合作详情的站内私信。
        </div>
      </div>

      <template #footer>
        <el-button @click="confirmDialogVisible = false">返回修改</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCooperation">
          立即提交并发送私信
        </el-button>
      </template>
    </el-dialog>

    <!-- 创作者处理合作邀约弹窗 -->
    <el-dialog
      v-model="replyDialogVisible"
      :title="replyAction === 'ACCEPTED' ? '确认接受商业合作' : '婉拒商业合作邀约'"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-input
        v-model.trim="replyNote"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        :placeholder="
          replyAction === 'ACCEPTED'
            ? '可附上你的档期说明或对接备注（选填，将同步私信通知发起方）...'
            : '可附上婉拒原因或后续合作建议（选填，将同步私信通知发起方）...'
        "
      />
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button
          :type="replyAction === 'ACCEPTED' ? 'primary' : 'danger'"
          :loading="actionBusyId !== null"
          @click="confirmReplyAction"
        >
          {{ replyAction === 'ACCEPTED' ? '确认接受并私信通知' : '确认婉拒并私信通知' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  ArrowLeft,
  CaretRight,
  ChatDotRound,
  Iphone,
  Message as MessageIcon,
  Phone,
  Promotion,
  Refresh,
  Search,
} from "@element-plus/icons-vue";
import defaultAvatar from "@/assets/default.png";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  createCooperationRequestService,
  getCooperationOptionsService,
  getMyCooperationRequestsService,
  updateCooperationStatusService,
} from "@/api/cooperation";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const currentUser = ref({});
const creators = ref([]);
const cooperationTypes = ref([]);
const contactMethods = ref([]);
const sentRequests = ref([]);
const receivedRequests = ref([]);

const loading = ref(true);
const recordsLoading = ref(false);
const submitting = ref(false);
const creatorKeyword = ref("");
const activeTab = ref("sent");

const form = ref({
  targetUserId: null,
  cooperationType: "定制商单视频",
  contactMethod: "MESSAGE",
  contactInfo: "",
  budgetInput: "",
  subject: "",
  detail: "",
});

const confirmDialogVisible = ref(false);
const replyDialogVisible = ref(false);
const replyTargetReq = ref(null);
const replyAction = ref("ACCEPTED");
const replyNote = ref("");
const actionBusyId = ref(null);

const filteredCreators = computed(() => {
  const kw = creatorKeyword.value.trim().toLowerCase();
  if (!kw) return creators.value;
  return creators.value.filter(
    (c) =>
      (c.nickname || "").toLowerCase().includes(kw) ||
      (c.username || "").toLowerCase().includes(kw) ||
      (c.mainCategory || "").toLowerCase().includes(kw)
  );
});

const selectedCreator = computed(() =>
  creators.value.find((c) => c.userId === form.value.targetUserId)
);

const pendingReceivedCount = computed(
  () => receivedRequests.value.filter((r) => r.status === "PENDING").length
);

const displayedRequests = computed(() =>
  activeTab.value === "sent" ? sentRequests.value : receivedRequests.value
);

const contactInputLabel = computed(() => {
  switch (form.value.contactMethod) {
    case "PHONE":
      return "联系电话";
    case "EMAIL":
      return "联系邮箱";
    case "SMS":
      return "接收短信号码";
    default:
      return "联系方式";
  }
});

const contactInputPlaceholder = computed(() => {
  switch (form.value.contactMethod) {
    case "PHONE":
      return "请输入你的联系电话，方便创作者回拨对接";
    case "EMAIL":
      return "请输入你的商务电子邮箱，例如 bd@brand.com";
    case "SMS":
      return "请输入你的手机号码，便于短信沟通";
    default:
      return "";
  }
});

function onAvatarError(event) {
  if (event?.target && event.target.src !== defaultAvatar) {
    event.target.src = defaultAvatar;
  }
}

function selectCreator(creator) {
  form.value.targetUserId = creator.userId;
}

function selectChannel(code) {
  form.value.contactMethod = code;
  if (code === "MESSAGE") {
    form.value.contactInfo = "";
  }
}

function formatContactMethod(code) {
  switch (code) {
    case "PHONE":
      return "电话沟通";
    case "EMAIL":
      return "电子邮箱";
    case "SMS":
      return "短信联系";
    default:
      return "站内私信";
  }
}

function formatStatus(status) {
  switch (status) {
    case "ACCEPTED":
      return "已接受";
    case "REJECTED":
      return "已婉拒";
    case "CANCELLED":
      return "已撤回";
    default:
      return "待回应";
  }
}

function statusClass(status) {
  switch (status) {
    case "ACCEPTED":
      return "accepted";
    case "REJECTED":
      return "rejected";
    case "CANCELLED":
      return "cancelled";
    default:
      return "pending";
  }
}

function formatDateTime(raw) {
  if (!raw) return "--";
  const str = String(raw).replace("T", " ");
  return str.length >= 16 ? str.substring(0, 16) : str;
}

function openConfirmModal() {
  if (!form.value.targetUserId) {
    ElMessage.warning("请先在左侧或下拉框选择要合作的内容创作者");
    return;
  }
  if (!form.value.cooperationType) {
    ElMessage.warning("请选择合作方式");
    return;
  }
  if (!form.value.subject.trim()) {
    ElMessage.warning("请填写合作项目主题");
    return;
  }
  if (form.value.contactMethod !== "MESSAGE" && !form.value.contactInfo.trim()) {
    ElMessage.warning(`请填写${contactInputLabel.value}`);
    return;
  }
  if (!form.value.detail.trim()) {
    ElMessage.warning("请填写合作需求说明");
    return;
  }
  confirmDialogVisible.value = true;
}

async function submitCooperation() {
  if (submitting.value) return;
  submitting.value = true;
  try {
    const budgetVal =
      form.value.budgetInput !== "" && form.value.budgetInput !== null
        ? Number(form.value.budgetInput)
        : null;

    const res = await createCooperationRequestService({
      targetUserId: form.value.targetUserId,
      cooperationType: form.value.cooperationType,
      contactMethod: form.value.contactMethod,
      contactInfo: form.value.contactInfo,
      budget: Number.isFinite(budgetVal) ? budgetVal : null,
      subject: form.value.subject,
      detail: form.value.detail,
    });

    if (res?.code !== 0) {
      ElMessage.error(res?.message || "发起商业合作失败");
      return;
    }

    confirmDialogVisible.value = false;
    ElMessage.success("合作申请已提交入库，并已自动向对方发送站内私信！");
    form.value.subject = "";
    form.value.detail = "";
    form.value.budgetInput = "";
    activeTab.value = "sent";
    await loadMyRequests();
  } catch (err) {
    ElMessage.error(err?.response?.data?.message || "提交失败，请稍后重试");
  } finally {
    submitting.value = false;
  }
}

function openReplyModal(req, action) {
  replyTargetReq.value = req;
  replyAction.value = action;
  replyNote.value = "";
  replyDialogVisible.value = true;
}

async function confirmReplyAction() {
  if (!replyTargetReq.value) return;
  const reqId = replyTargetReq.value.requestId;
  actionBusyId.value = reqId;
  try {
    const res = await updateCooperationStatusService(reqId, replyAction.value, replyNote.value);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "操作失败");
      return;
    }
    replyDialogVisible.value = false;
    ElMessage.success(
      replyAction.value === "ACCEPTED"
        ? "已接受该商业合作，并已私信通知发起方"
        : "已婉拒该商业合作，并已私信通知发起方"
    );
    await loadMyRequests();
  } finally {
    actionBusyId.value = null;
  }
}

async function handleCancelRequest(req) {
  try {
    await ElMessageBox.confirm(
      `确定撤回向「${req.targetNickname || req.targetUsername}」发起的合作申请《${req.subject}》吗？`,
      "撤回合作申请",
      {
        confirmButtonText: "确认撤回",
        cancelButtonText: "取消",
        type: "warning",
      }
    );
  } catch {
    return;
  }

  actionBusyId.value = req.requestId;
  try {
    const res = await updateCooperationStatusService(req.requestId, "CANCELLED", "");
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "撤回失败");
      return;
    }
    ElMessage.success("已撤回该合作申请");
    await loadMyRequests();
  } finally {
    actionBusyId.value = null;
  }
}

async function loadMyRequests() {
  recordsLoading.value = true;
  try {
    const res = await getMyCooperationRequestsService();
    if (res?.code === 0 && res.data) {
      sentRequests.value = Array.isArray(res.data.sent) ? res.data.sent : [];
      receivedRequests.value = Array.isArray(res.data.received) ? res.data.received : [];
    }
  } finally {
    recordsLoading.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goBackHub() {
  if (Number(currentUser.value?.roleId) === 3) {
    router.push("/Advertiser");
  } else {
    router.push("/CreatHome");
  }
}

function openMessenger(targetUserId) {
  if (targetUserId) {
    router.push({ path: "/im", query: { targetId: targetUserId } });
  } else {
    router.push("/im");
  }
}

onMounted(async () => {
  currentUser.value = userInfoStore.info || {};
  try {
    const [optRes, myRes] = await Promise.all([
      getCooperationOptionsService(),
      getMyCooperationRequestsService(),
    ]);
    if (optRes?.code === 0 && optRes.data) {
      creators.value = Array.isArray(optRes.data.creators) ? optRes.data.creators : [];
      cooperationTypes.value = Array.isArray(optRes.data.cooperationTypes)
        ? optRes.data.cooperationTypes
        : [];
      contactMethods.value = Array.isArray(optRes.data.contactMethods)
        ? optRes.data.contactMethods
        : [];
      if (creators.value.length > 0 && !form.value.targetUserId) {
        form.value.targetUserId = creators.value[0].userId;
      }
      if (cooperationTypes.value.length > 0) {
        form.value.cooperationType = cooperationTypes.value[0].code;
      }
    }
    if (myRes?.code === 0 && myRes.data) {
      sentRequests.value = Array.isArray(myRes.data.sent) ? myRes.data.sent : [];
      receivedRequests.value = Array.isArray(myRes.data.received) ? myRes.data.received : [];
      if (
        Number(currentUser.value?.roleId) === 1 &&
        receivedRequests.value.length > 0 &&
        sentRequests.value.length === 0
      ) {
        activeTab.value = "received";
      }
    }
  } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
.coop-page,
.coop-page * {
  box-sizing: border-box;
}

.coop-page {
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

.main-content {
  max-width: 1280px;
  margin: 0 auto;
  padding: 26px 24px 56px;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.hero-card {
  border-radius: 18px;
  padding: 26px 30px;
  color: #fff;
  background: linear-gradient(125deg, #0f1b33 0%, #1c3468 58%, #2952a8 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.hero-pill {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: #c7d8ff;
}

.hero-text h1 {
  margin: 10px 0 6px;
  font-size: 24px;
  font-weight: 750;
}

.hero-text p {
  margin: 0;
  font-size: 13.5px;
  color: rgba(226, 235, 252, 0.86);
  max-width: 620px;
}

.hero-stats {
  display: flex;
  gap: 14px;
}

.stat-box {
  min-width: 116px;
  padding: 12px 16px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
}

.stat-label {
  display: block;
  font-size: 12px;
  color: rgba(226, 235, 252, 0.8);
}

.stat-val {
  display: block;
  margin-top: 4px;
  font-size: 22px;
  font-weight: 750;
}

.workspace-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.92fr) minmax(0, 1.08fr);
  gap: 22px;
  align-items: start;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 22px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.panel-head h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 750;
}

.panel-sub {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #7c8aa5;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 0 12px;
  height: 34px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #f8faff;
}

.search-icon {
  width: 14px;
  height: 14px;
  color: #7c8aa5;
}

.search-box input {
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  width: 160px;
}

.creator-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 560px;
  overflow-y: auto;
  padding-right: 4px;
}

.creator-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1.5px solid #e6ecf6;
  background: #fbfcff;
  cursor: pointer;
  transition: all 0.16s ease;
}

.creator-card:hover {
  border-color: #bfd1fb;
  background: #f4f7ff;
}

.creator-card.selected {
  border-color: #315fea;
  background: #eef3ff;
}

.creator-avatar {
  width: 46px;
  height: 46px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #dce3ef;
  flex-shrink: 0;
}

.creator-info {
  flex: 1;
  min-width: 0;
}

.creator-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.creator-name {
  font-size: 14.5px;
  font-weight: 700;
}

.creator-cat {
  font-size: 11px;
  font-weight: 650;
  color: #254ecb;
  background: #e3ecff;
  padding: 2px 7px;
  border-radius: 999px;
}

.creator-handle {
  font-size: 12px;
  color: #7c8aa5;
  margin-top: 2px;
}

.creator-metrics {
  margin-top: 5px;
  font-size: 12px;
  color: #52627f;
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
}

.select-indicator {
  font-size: 12px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dce3ef;
  color: #4c5a73;
  flex-shrink: 0;
}

.creator-card.selected .select-indicator {
  background: #315fea;
  border-color: #315fea;
  color: #fff;
}

.proposal-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.field-row {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 0.8fr);
  gap: 12px;
}

.field-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-group label {
  font-size: 13px;
  font-weight: 650;
  color: #2c3a54;
}

.req {
  color: #e14455;
}

.form-control {
  width: 100%;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px solid #d7dfed;
  background: #fbfcff;
  font: inherit;
  font-size: 13.5px;
  color: #17223a;
  outline: none;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.form-control:focus {
  background: #fff;
  border-color: #315fea;
}

.form-control.textarea {
  resize: vertical;
}

.char-hint {
  align-self: flex-end;
  font-size: 11.5px;
  color: #8b98b2;
}

.type-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.type-pill {
  text-align: left;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1.5px solid #e4eaf4;
  background: #fbfcff;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 3px;
  transition: all 0.16s ease;
}

.type-pill:hover {
  border-color: #bfd1fb;
}

.type-pill.active {
  border-color: #315fea;
  background: #eef3ff;
}

.type-title {
  font-size: 13px;
  font-weight: 700;
  color: #17223a;
}

.type-desc {
  font-size: 11.5px;
  color: #6b7a99;
  line-height: 1.35;
}

.channel-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.channel-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 9px 8px;
  border-radius: 10px;
  border: 1.5px solid #e4eaf4;
  background: #fbfcff;
  color: #3f4f6b;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.16s ease;
}

.channel-btn svg {
  width: 15px;
  height: 15px;
}

.channel-btn.active {
  border-color: #315fea;
  background: #315fea;
  color: #fff;
}

.submit-bar {
  margin-top: 4px;
  padding-top: 14px;
  border-top: 1px solid #eef2f8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.auto-pm-tip {
  font-size: 12.5px;
  color: #6b7a99;
}

.primary-submit-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 20px;
  border: none;
  border-radius: 10px;
  background: #315fea;
  color: #fff;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.18s ease;
}

.primary-submit-btn svg {
  width: 15px;
  height: 15px;
}

.primary-submit-btn:hover:not(:disabled) {
  background: #254ecb;
}

.records-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.tab-group {
  display: inline-flex;
  padding: 3px;
  border-radius: 10px;
  background: #eef2f8;
}

.record-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  padding: 7px 14px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 650;
  color: #4c5a73;
  cursor: pointer;
}

.record-tab.active {
  background: #fff;
  color: #254ecb;
  box-shadow: 0 1px 4px rgba(23, 34, 58, 0.08);
}

.tab-count {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #dde4f0;
  color: #4c5a73;
}

.tab-count.highlight {
  background: #e14455;
  color: #fff;
}

.refresh-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid #dce3ef;
  background: #fff;
  font-size: 12.5px;
  font-weight: 600;
  color: #3f4f6b;
  cursor: pointer;
}

.refresh-btn svg {
  width: 14px;
  height: 14px;
}

.table-wrap {
  overflow-x: auto;
}

.records-table {
  width: 100%;
  border-collapse: collapse;
}

.records-table th {
  padding: 12px 14px;
  text-align: left;
  font-size: 12.5px;
  font-weight: 700;
  color: #6b7a99;
  background: #f8faff;
  border-bottom: 1px solid #eef2f8;
}

.records-table td {
  padding: 14px;
  font-size: 13.5px;
  border-bottom: 1px solid #f1f4fa;
  vertical-align: middle;
}

.peer-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.peer-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #e4eaf4;
}

.peer-meta {
  display: flex;
  flex-direction: column;
}

.peer-nick {
  font-weight: 650;
}

.peer-handle {
  font-size: 11.5px;
  color: #7c8aa5;
}

.subject-line {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}

.type-tag {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 5px;
  background: #eef3ff;
  color: #254ecb;
}

.detail-line {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #64748b;
  max-width: 340px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reply-line {
  margin: 4px 0 0;
  font-size: 12px;
  color: #0e8a74;
}

.budget-cell {
  font-weight: 700;
  color: #17223a;
  white-space: nowrap;
}

.contact-cell {
  display: flex;
  flex-direction: column;
  font-size: 12.5px;
}

.contact-cell small {
  color: #7c8aa5;
}

.status-badge {
  display: inline-block;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.status-badge.pending {
  background: #fef3c7;
  color: #b45309;
}

.status-badge.accepted {
  background: #dcfce7;
  color: #15803d;
}

.status-badge.rejected {
  background: #fee2e2;
  color: #b91c1c;
}

.status-badge.cancelled {
  background: #f1f5f9;
  color: #64748b;
}

.time-cell {
  font-size: 12.5px;
  color: #7c8aa5;
  white-space: nowrap;
}

.ops-cell {
  text-align: right;
  white-space: nowrap;
}

.op-btn {
  padding: 5px 11px;
  border-radius: 7px;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  margin-left: 6px;
  border: 1px solid transparent;
}

.op-btn.chat {
  border-color: #d5e0fa;
  background: #eef3ff;
  color: #254ecb;
}

.op-btn.accept {
  border-color: #b9e8ce;
  background: #eaf8f0;
  color: #16794c;
}

.op-btn.reject,
.op-btn.cancel {
  border-color: #f7cdd2;
  background: #fff2f3;
  color: #c93b4b;
}

.confirm-summary {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.summary-row {
  display: flex;
  justify-content: space-between;
  padding: 8px 12px;
  border-radius: 8px;
  background: #f8faff;
  font-size: 13.5px;
}

.s-label {
  color: #6b7a99;
}

.summary-note {
  margin-top: 4px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #eef3ff;
  color: #254ecb;
  font-size: 12.5px;
  line-height: 1.55;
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

@media (max-width: 980px) {
  .workspace-grid {
    grid-template-columns: 1fr;
  }
  .channel-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
