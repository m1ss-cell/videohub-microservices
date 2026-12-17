<template>
  <div class="ad-page">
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
          <span class="nav-page-title">广告位购买</span>
        </div>

        <div class="nav-actions">
          <button type="button" class="nav-btn" @click="goAdvertiser">
            <ArrowLeft />
            <span>返回广告中心</span>
          </button>
          <button type="button" class="nav-btn primary-soft" @click="goPlacements">
            <Promotion />
            <span>去投放广告</span>
          </button>
        </div>
      </div>
    </header>

    <main class="main-content">
      <div class="page-head">
        <h1>购买首页轮播广告位</h1>
        <p>选择适合推广周期的广告位套餐，购买后即可在「投放广告」页面创建并上线推广。</p>
      </div>

      <div class="checkout-grid">
        <!-- 左侧：套餐选择 -->
        <section class="panel-card">
          <div class="card-head">
            <h2>选择广告位时长</h2>
            <span class="unit-tag">由服务端统一定价</span>
          </div>

          <div class="plan-grid">
            <button
              v-for="plan in plans"
              :key="plan.days"
              type="button"
              :class="['plan-card', { selected: Number(adSlotOrder.leaseTerm) === plan.days }]"
              @click="adSlotOrder.leaseTerm = plan.days"
            >
              <div class="plan-top">
                <span class="plan-days">{{ plan.label }}</span>
                <span v-if="plan.badge" class="plan-badge">{{ plan.badge }}</span>
              </div>
              <div class="plan-price">¥{{ formatMoney(plan.price) }}</div>
              <p class="plan-desc">{{ plan.desc }}</p>
            </button>
          </div>
        </section>

        <!-- 右侧：订单确认 -->
        <aside class="panel-card summary-card">
          <h2>订单明细</h2>

          <dl class="summary-list">
            <div class="summary-row">
              <dt>当前账号</dt>
              <dd>{{ user.nickname || user.username || '--' }}</dd>
            </div>
            <div class="summary-row">
              <dt>当前已支付可用广告位</dt>
              <dd>{{ usableSlotCount }} 个</dd>
            </div>
            <div class="summary-row">
              <dt>本次购买时长</dt>
              <dd>{{ adSlotOrder.leaseTerm }} 天</dd>
            </div>
            <div class="summary-row">
              <dt>定价方式</dt>
              <dd>服务端校验计价</dd>
            </div>
          </dl>

          <div class="total-bar">
            <span>应付总额</span>
            <strong class="total-amount">¥{{ formatMoney(estimatedPrice) }}</strong>
          </div>

          <button
            type="button"
            class="primary-btn"
            :disabled="submitting"
            @click="buyAdSlot"
          >
            <ShoppingBag />
            <span>{{ submitting ? '正在创建订单...' : '提交订单并去支付' }}</span>
          </button>

          <button
            v-if="purchased"
            type="button"
            class="secondary-btn"
            @click="goPlacements"
          >
            <span>立即前往投放广告</span>
            <ArrowRight />
          </button>
        </aside>
      </div>

      <!-- 支付确认弹窗 -->
      <el-dialog
        v-model="payDialogVisible"
        title="确认支付广告位订单"
        width="420px"
        :close-on-click-modal="false"
      >
        <div v-if="pendingOrder" style="display: flex; flex-direction: column; gap: 10px; font-size: 14px;">
          <div>订单编号：<strong>#{{ pendingOrder.adSlotOrderId }}</strong></div>
          <div>购买时长：<strong>{{ pendingOrder.leaseTerm }} 天</strong></div>
          <div>服务端核定金额：<strong style="color: #254ecb; font-size: 18px;">¥{{ formatMoney(pendingOrder.total) }}</strong></div>
          <p style="margin: 4px 0 0; font-size: 12.5px; color: #64748b;">
            订单当前为「待支付」状态，确认支付后该广告位额度才会激活可用。
          </p>
        </div>
        <template #footer>
          <el-button @click="payDialogVisible = false">稍后支付</el-button>
          <el-button type="primary" :loading="confirmingPay" @click="confirmOrderPayment">
            确认支付
          </el-button>
        </template>
      </el-dialog>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import {
  ArrowLeft,
  ArrowRight,
  CaretRight,
  Promotion,
  ShoppingBag,
} from "@element-plus/icons-vue";
import { useUserInfoStore } from "@/stores/userInfo";
import {
  adSlotOrderConfirmPaymentService,
  adSlotOrderCreateService,
  adSlotOrderFindUsable,
  adSlotPlansService,
} from "@/api/adSlotOrder";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const user = ref({});
const usableSlotCount = ref(0);
const submitting = ref(false);
const confirmingPay = ref(false);
const purchased = ref(false);
const payDialogVisible = ref(false);
const pendingOrder = ref(null);

const plans = ref([
  { days: 1, label: "1 天体验", price: 1000, desc: "适合短期活动预热或快速测试素材点击率。" },
  { days: 7, label: "7 天周卡", badge: "97折", price: 6800, desc: "覆盖完整自然周，适合新品上线推广。" },
  { days: 30, label: "30 天月卡", badge: "推荐", price: 26800, desc: "稳定持续曝光，适合品牌长期引流。" },
  { days: 90, label: "90 天季卡", badge: "优惠", price: 75000, desc: "季度连续投放，巩固平台用户心智。" },
  { days: 365, label: "365 天年卡", badge: "超值", price: 280000, desc: "全年常驻轮播推广，最大化品牌声量。" },
]);

const adSlotOrder = ref({
  leaseTerm: 30,
});

const estimatedPrice = computed(() => {
  const matched = plans.value.find((p) => Number(p.days) === Number(adSlotOrder.value.leaseTerm));
  return matched ? Number(matched.price) : 0;
});

function formatMoney(val) {
  return Number(val || 0).toLocaleString("zh-CN");
}

async function refreshUsableSlots() {
  if (!user.value.userId) return;
  try {
    const res = await adSlotOrderFindUsable(user.value.userId);
    usableSlotCount.value = Array.isArray(res?.data) ? res.data.length : 0;
  } catch (e) {
    // 忽略统计拉取失败
  }
}

async function buyAdSlot() {
  if (!user.value.userId) {
    ElMessage.warning("请先登录账号");
    return;
  }
  submitting.value = true;
  try {
    const res = await adSlotOrderCreateService({
      leaseTerm: Number(adSlotOrder.value.leaseTerm),
    });
    if (res?.code !== 0 || !res?.data) {
      ElMessage.error(res?.message || "创建订单失败");
      return;
    }
    pendingOrder.value = res.data;
    payDialogVisible.value = true;
  } finally {
    submitting.value = false;
  }
}

async function confirmOrderPayment() {
  if (!pendingOrder.value?.adSlotOrderId || confirmingPay.value) return;
  confirmingPay.value = true;
  try {
    const res = await adSlotOrderConfirmPaymentService(pendingOrder.value.adSlotOrderId);
    if (res?.code !== 0) {
      ElMessage.error(res?.message || "支付确认失败");
      return;
    }
    ElMessage.success("支付确认成功，广告位额度已激活");
    payDialogVisible.value = false;
    pendingOrder.value = null;
    purchased.value = true;
    await refreshUsableSlots();
  } finally {
    confirmingPay.value = false;
  }
}

function goHome() {
  router.push("/home");
}

function goAdvertiser() {
  router.push("/Advertiser");
}

function goPlacements() {
  router.push("/Placements");
}

onMounted(async () => {
  user.value = userInfoStore.info || {};
  try {
    const planRes = await adSlotPlansService();
    if (planRes?.code === 0 && Array.isArray(planRes.data) && planRes.data.length > 0) {
      plans.value = planRes.data;
    }
  } catch {
    // 使用内置默认展示价，提交时仍由服务端计价
  }
  refreshUsableSlots();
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
  max-width: 1120px;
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
  max-width: 1120px;
  margin: 0 auto;
  padding: 26px 24px 56px;
}

.page-head {
  margin-bottom: 22px;
}

.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 750;
}

.page-head p {
  margin: 6px 0 0;
  font-size: 14px;
  color: #64748b;
}

.checkout-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) 360px;
  gap: 24px;
  align-items: start;
}

.panel-card {
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 16px;
  padding: 24px;
  box-shadow: 0 6px 20px rgba(23, 34, 58, 0.04);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.card-head h2,
.summary-card h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
}

.unit-tag {
  font-size: 12.5px;
  font-weight: 600;
  color: #254ecb;
  background: #eef3ff;
  padding: 4px 10px;
  border-radius: 999px;
}

.plan-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.plan-card {
  text-align: left;
  padding: 18px;
  border-radius: 14px;
  border: 1.5px solid #e2e8f4;
  background: #fbfcff;
  cursor: pointer;
  transition: all 0.18s ease;
}

.plan-card:hover {
  border-color: #b8c9f9;
  background: #f5f8ff;
}

.plan-card.selected {
  border-color: #315fea;
  background: #eef3ff;
  box-shadow: 0 0 0 3px rgba(49, 95, 234, 0.12);
}

.plan-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.plan-days {
  font-size: 15px;
  font-weight: 700;
  color: #17223a;
}

.plan-badge {
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: #315fea;
  padding: 2px 8px;
  border-radius: 999px;
}

.plan-price {
  margin-top: 10px;
  font-size: 24px;
  font-weight: 750;
  color: #254ecb;
  font-variant-numeric: tabular-nums;
}

.plan-desc {
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.5;
  color: #64748b;
}

.summary-list {
  margin: 18px 0 0;
  padding: 0;
}

.summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 0;
  border-bottom: 1px solid #f0f3f9;
  font-size: 14px;
}

.summary-row dt {
  color: #6b7a99;
}

.summary-row dd {
  margin: 0;
  font-weight: 650;
  color: #17223a;
}

.total-bar {
  margin: 18px 0 20px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #f6f8fc;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.total-bar span {
  font-size: 13.5px;
  font-weight: 600;
  color: #4c5a73;
}

.total-amount {
  font-size: 26px;
  font-weight: 750;
  color: #254ecb;
  font-variant-numeric: tabular-nums;
}

.primary-btn,
.secondary-btn {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 12px 18px;
  border-radius: 11px;
  font-size: 14.5px;
  font-weight: 650;
  cursor: pointer;
  transition: all 0.18s ease;
}

.primary-btn {
  border: none;
  background: #315fea;
  color: #fff;
  box-shadow: 0 8px 18px rgba(49, 95, 234, 0.24);
}

.primary-btn svg,
.secondary-btn svg {
  width: 16px;
  height: 16px;
}

.primary-btn:hover:not(:disabled) {
  background: #254ecb;
}

.primary-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.secondary-btn {
  margin-top: 10px;
  border: 1px solid #d5e0fa;
  background: #eef3ff;
  color: #254ecb;
}

.secondary-btn:hover {
  background: #e1ebff;
}

@media (max-width: 900px) {
  .checkout-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .plan-grid {
    grid-template-columns: 1fr;
  }
}
</style>
