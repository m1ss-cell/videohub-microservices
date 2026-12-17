<template>
  <main class="admin-auth-page">
    <section class="auth-hero" aria-labelledby="admin-hero-title">
      <div class="brand" @click="goUserLogin" title="返回普通用户登录">
        <span class="brand-mark" aria-hidden="true">
          <CaretRight />
        </span>
        <span class="brand-name">VideoHub</span>
        <span class="console-tag">Admin</span>
      </div>

      <div class="hero-copy">
        <span class="hero-pill">平台治理与运营后台</span>
        <h2 id="admin-hero-title">守护内容安全，<br />高效管理社区生态。</h2>
        <p>仅限平台管理员登录，统一处理评论弹幕审核、账号风控与会员权限配置。</p>

        <ul class="hero-highlights">
          <li>
            <CircleCheck />
            <span>社区评论与弹幕审核一站式处理</span>
          </li>
          <li>
            <CircleCheck />
            <span>用户状态管控、密码重置与权限分配</span>
          </li>
          <li>
            <CircleCheck />
            <span>独立管理员入口，严格校验管理员身份</span>
          </li>
        </ul>
      </div>

      <div class="hero-footer">
        <span>VideoHub Administration Console</span>
      </div>
    </section>

    <section class="auth-main" aria-labelledby="admin-form-title">
      <div class="auth-card">
        <div class="card-top-badge">
          <Lock />
          <span>管理员安全验证</span>
        </div>

        <header class="form-heading">
          <h1 id="admin-form-title">管理员登录</h1>
          <p>请使用平台管理员账号（`roleId = 4`）登录管理后台。</p>
        </header>

        <form class="auth-form" novalidate @input="feedback.error = ''" @submit.prevent="submit">
          <div class="field">
            <label for="admin-username">管理员账号</label>
            <div class="input-wrap">
              <User class="field-icon" aria-hidden="true" />
              <input
                id="admin-username"
                v-model="credentials.username"
                type="text"
                name="username"
                autocomplete="username"
                placeholder="输入管理员用户名"
                required
              />
            </div>
          </div>

          <div class="field">
            <label for="admin-password">登录密码</label>
            <div class="input-wrap">
              <Lock class="field-icon" aria-hidden="true" />
              <input
                id="admin-password"
                v-model="credentials.password"
                :type="showPassword ? 'text' : 'password'"
                name="password"
                autocomplete="current-password"
                placeholder="输入登录密码"
                required
              />
              <button
                class="visibility-button"
                type="button"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <component :is="showPassword ? Hide : View" aria-hidden="true" />
              </button>
            </div>
          </div>

          <div class="field">
            <label for="admin-captcha">图形验证码</label>
            <div class="captcha-row">
              <div class="input-wrap">
                <Key class="field-icon" aria-hidden="true" />
                <input
                  id="admin-captcha"
                  v-model="captchaCode"
                  type="text"
                  maxlength="4"
                  autocomplete="off"
                  autocapitalize="characters"
                  spellcheck="false"
                  placeholder="输入 4 位验证码"
                  required
                />
              </div>
              <button
                class="captcha-image"
                type="button"
                aria-label="换一张图形验证码"
                title="点击换一张"
                :disabled="captchaLoading || submitting"
                @click="refreshCaptcha"
              >
                <img v-if="challenge" :src="challenge.image" alt="图形验证码" />
                <span v-else>{{ captchaLoading ? '加载中…' : '点击重试' }}</span>
              </button>
            </div>
            <p v-if="captchaError" class="feedback error" role="status">{{ captchaError }}</p>
          </div>

          <p v-if="feedback.error" class="feedback error" role="alert">{{ feedback.error }}</p>

          <button class="submit-button" type="submit" :disabled="submitting">
            <span>{{ submitting ? '正在验证身份…' : '登录管理后台' }}</span>
            <ArrowRight aria-hidden="true" />
          </button>
        </form>

        <div class="card-footer">
          <button type="button" class="back-link" @click="goUserLogin">
            <ArrowLeft />
            <span>返回普通用户登录</span>
          </button>
        </div>
      </div>
    </section>
  </main>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import {
  ArrowLeft,
  ArrowRight,
  CaretRight,
  CircleCheck,
  Hide,
  Key,
  Lock,
  User,
  View,
} from "@element-plus/icons-vue";
import { userCaptchaService, userGetByUserId, userLoginService } from "@/api/user";
import { useUserInfoStore } from "@/stores/userInfo";

const router = useRouter();
const userInfoStore = useUserInfoStore();

const credentials = reactive({ username: "", password: "" });
const feedback = reactive({ error: "" });
const showPassword = ref(false);
const challenge = ref(null);
const captchaCode = ref("");
const captchaLoading = ref(false);
const captchaError = ref("");
const submitting = ref(false);
let captchaRequest = 0;

onMounted(refreshCaptcha);
onUnmounted(() => {
  captchaRequest += 1;
});

async function refreshCaptcha() {
  const requestId = ++captchaRequest;
  challenge.value = null;
  captchaCode.value = "";
  captchaError.value = "";
  captchaLoading.value = true;
  try {
    const result = await userCaptchaService();
    if (requestId !== captchaRequest) return;
    if (result.code === 0 && result.data?.captchaId && result.data?.image) {
      challenge.value = result.data;
    } else {
      captchaError.value = result.message || "验证码加载失败，请点击重试。";
    }
  } catch {
    if (requestId === captchaRequest) {
      captchaError.value = "验证码加载失败，请点击重试。";
    }
  } finally {
    if (requestId === captchaRequest) {
      captchaLoading.value = false;
    }
  }
}

async function submit() {
  if (submitting.value) return;
  feedback.error = "";

  const username = credentials.username.trim();
  const password = credentials.password;
  const code = captchaCode.value.trim();

  if (!username || !password.trim()) {
    feedback.error = "请输入管理员账号和密码。";
    return;
  }
  if (!challenge.value || code.length !== 4) {
    feedback.error = challenge.value
      ? "请输入图片中的 4 位验证码。"
      : "请先加载图形验证码。";
    return;
  }

  submitting.value = true;
  let loggedIn = false;
  try {
    const result = await userLoginService({
      username,
      password,
      captchaId: challenge.value.captchaId,
      captchaCode: code,
    });
    if (result.code !== 0) {
      feedback.error = result.message || "登录失败，请检查账号或密码。";
      return;
    }
    if (result.data?.roleId !== 4) {
      feedback.error = "该账号不是平台管理员，无法登录管理后台。";
      return;
    }

    const profile = await userGetByUserId(result.data.userId, { showErrorAlert: false });
    if (profile.code !== 0 || !profile.data) {
      feedback.error = "加载管理员资料失败，请重试。";
      return;
    }

    const safeProfile = { ...profile.data };
    delete safeProfile.password;
    userInfoStore.setInfo(safeProfile);
    sessionStorage.setItem("user", JSON.stringify(safeProfile));
    await router.push("/adminHome/CommunityManagement");
    loggedIn = true;
  } catch {
    feedback.error = "暂时无法连接服务，请稍后重试。";
  } finally {
    if (!loggedIn) void refreshCaptcha();
    submitting.value = false;
  }
}

function goUserLogin() {
  router.push("/");
}
</script>

<style scoped>
.admin-auth-page,
.admin-auth-page * {
  box-sizing: border-box;
}

.admin-auth-page {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  min-height: 100vh;
  background: #f5f7fb;
  color: #17223a;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

.auth-hero {
  padding: clamp(2rem, 4.8vw, 4.5rem);
  color: #f7faff;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 3rem;
  background:
    radial-gradient(circle at 18% 22%, rgba(77, 124, 255, 0.32), transparent 46%),
    radial-gradient(circle at 82% 78%, rgba(49, 95, 234, 0.38), transparent 50%),
    linear-gradient(145deg, #091224 0%, #112244 55%, #193469 100%);
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  width: fit-content;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: #315fea;
  color: #fff;
  box-shadow: 0 6px 16px rgba(49, 95, 234, 0.35);
}

.brand-mark svg {
  width: 22px;
  height: 22px;
}

.brand-name {
  font-size: 20px;
  font-weight: 750;
  letter-spacing: -0.03em;
}

.console-tag {
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.22);
  color: #c8daff;
}

.hero-pill {
  display: inline-block;
  font-size: 12px;
  font-weight: 650;
  color: #b7ceff;
  background: rgba(49, 95, 234, 0.28);
  border: 1px solid rgba(132, 166, 255, 0.35);
  padding: 5px 12px;
  border-radius: 999px;
  margin-bottom: 18px;
}

.hero-copy h2 {
  margin: 0;
  font-size: clamp(2rem, 3.6vw, 3.2rem);
  font-weight: 750;
  line-height: 1.24;
  letter-spacing: -0.03em;
}

.hero-copy p {
  margin: 16px 0 0;
  font-size: 15px;
  line-height: 1.7;
  color: rgba(225, 234, 249, 0.84);
  max-width: 460px;
}

.hero-highlights {
  list-style: none;
  margin: 28px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.hero-highlights li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  color: rgba(235, 242, 255, 0.9);
}

.hero-highlights svg {
  width: 18px;
  height: 18px;
  color: #7aa4ff;
  flex-shrink: 0;
}

.hero-footer {
  font-size: 12.5px;
  color: rgba(196, 212, 242, 0.65);
}

.auth-main {
  display: grid;
  place-items: center;
  padding: clamp(1.5rem, 4vw, 4rem);
}

.auth-card {
  width: min(100%, 440px);
  background: #fff;
  border: 1px solid #e4eaf4;
  border-radius: 20px;
  padding: 36px 34px 28px;
  box-shadow: 0 14px 36px rgba(15, 27, 51, 0.08);
}

.card-top-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 650;
  color: #254ecb;
  background: #eef3ff;
  border: 1px solid #d5e0fa;
  padding: 5px 11px;
  border-radius: 999px;
}

.card-top-badge svg {
  width: 14px;
  height: 14px;
}

.form-heading {
  margin: 18px 0 24px;
}

.form-heading h1 {
  margin: 0;
  font-size: 28px;
  font-weight: 750;
  letter-spacing: -0.02em;
}

.form-heading p {
  margin: 6px 0 0;
  font-size: 13.5px;
  color: #64748b;
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.field label {
  font-size: 13.5px;
  font-weight: 650;
  color: #2c3a54;
}

.input-wrap {
  position: relative;
  display: flex;
  align-items: center;
  border: 1.5px solid #dce3ef;
  border-radius: 11px;
  background: #f8faff;
  padding: 0 12px;
  transition: border-color 0.18s ease, background-color 0.18s ease, box-shadow 0.18s ease;
}

.input-wrap:focus-within {
  background: #fff;
  border-color: #315fea;
  box-shadow: 0 0 0 3px rgba(49, 95, 234, 0.12);
}

.field-icon {
  width: 17px;
  height: 17px;
  color: #7c8aa5;
  flex-shrink: 0;
}

.input-wrap input {
  flex: 1;
  min-width: 0;
  height: 44px;
  border: none;
  background: transparent;
  outline: none;
  padding: 0 10px;
  font: inherit;
  font-size: 14.5px;
  color: #17223a;
}

.visibility-button {
  display: grid;
  place-items: center;
  border: none;
  background: transparent;
  color: #7c8aa5;
  cursor: pointer;
  padding: 4px;
}

.visibility-button svg {
  width: 17px;
  height: 17px;
}

.captcha-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 128px;
  gap: 10px;
}

.captcha-image {
  height: 47px;
  border: 1.5px solid #dce3ef;
  border-radius: 11px;
  background: #f5f7fb;
  padding: 0;
  overflow: hidden;
  cursor: pointer;
  display: grid;
  place-items: center;
  font-size: 12.5px;
  color: #5b6b88;
}

.captcha-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.feedback {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  padding: 9px 12px;
  border-radius: 9px;
}

.feedback.error {
  color: #c93b4b;
  background: #fff2f3;
  border: 1px solid #f7cdd2;
}

.submit-button {
  margin-top: 6px;
  height: 46px;
  border: none;
  border-radius: 11px;
  background: #315fea;
  color: #fff;
  font: inherit;
  font-size: 15px;
  font-weight: 650;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(49, 95, 234, 0.25);
  transition: background-color 0.18s ease, transform 0.15s ease;
}

.submit-button svg {
  width: 17px;
  height: 17px;
}

.submit-button:hover:not(:disabled) {
  background: #254ecb;
}

.submit-button:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.card-footer {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px solid #eef2f8;
  display: flex;
  justify-content: center;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  color: #5b6b88;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 8px;
  transition: color 0.18s ease, background-color 0.18s ease;
}

.back-link svg {
  width: 15px;
  height: 15px;
}

.back-link:hover {
  color: #254ecb;
  background: #eef3ff;
}

@media (max-width: 900px) {
  .admin-auth-page {
    grid-template-columns: 1fr;
  }

  .auth-hero {
    display: none;
  }
}
</style>
