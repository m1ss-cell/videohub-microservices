<template>
  <main class="auth-page">
    <section class="auth-hero" aria-labelledby="hero-title">
      <div class="brand">
        <span class="brand-mark" aria-hidden="true"><CaretRight /></span>
        <span>VideoHub</span>
      </div>
      <div class="hero-copy">
        <h2 id="hero-title">每一个好故事，<br>都值得被看见。</h2>
        <p>发现有趣的视频，也分享你的作品。</p>
      </div>
    </section>

    <section class="auth-main" aria-labelledby="form-title">
      <div class="auth-content">
        <div class="mode-switch" role="group" aria-label="账号操作">
          <button type="button" :aria-pressed="!isRegistering" :disabled="submitting" @click="switchMode(false)">登录</button>
          <button type="button" :aria-pressed="isRegistering" :disabled="submitting" @click="switchMode(true)">注册</button>
        </div>

        <header class="form-heading">
          <h1 id="form-title">{{ isRegistering ? '创建账号' : '欢迎回来' }}</h1>
          <p>{{ isRegistering ? '选择用户名，设置你的登录密码。' : '登录后继续观看、互动和创作。' }}</p>
        </header>

        <form class="auth-form" novalidate @input="feedback.error = ''" @submit.prevent="submit">
          <div class="field">
            <label for="auth-username">用户名</label>
            <div class="input-wrap">
              <User class="field-icon" aria-hidden="true" />
              <input id="auth-username" v-model="credentials.username" type="text" name="username"
                     autocomplete="username" placeholder="输入用户名" required>
            </div>
          </div>

          <div class="field">
            <label for="auth-password">密码</label>
            <div class="input-wrap">
              <Lock class="field-icon" aria-hidden="true" />
              <input id="auth-password" v-model="credentials.password" name="password"
                     :type="showPassword ? 'text' : 'password'" :autocomplete="isRegistering ? 'new-password' : 'current-password'"
                     :placeholder="isRegistering ? '设置 6–20 个字符的密码' : '输入密码'" required>
              <button class="visibility-button" type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                      @click="showPassword = !showPassword">
                <component :is="showPassword ? Hide : View" aria-hidden="true" />
              </button>
            </div>
          </div>

          <div v-if="isRegistering" class="field">
            <label for="auth-confirm-password">确认密码</label>
            <div class="input-wrap">
              <Lock class="field-icon" aria-hidden="true" />
              <input id="auth-confirm-password" v-model="confirmPassword" name="confirm-password"
                     :type="showPassword ? 'text' : 'password'" autocomplete="new-password"
                     placeholder="再次输入密码" required>
            </div>
          </div>

          <div v-else class="field">
            <label for="auth-captcha">图形验证码</label>
            <div class="captcha-row">
              <div class="input-wrap">
                <Key class="field-icon" aria-hidden="true" />
                <input id="auth-captcha" v-model="captchaCode" name="captchaCode" type="text" maxlength="4"
                       autocomplete="off" autocapitalize="characters" spellcheck="false"
                       placeholder="输入验证码" required>
              </div>
              <button class="captcha-image" type="button" aria-label="换一张图形验证码" title="点击换一张"
                      :disabled="captchaLoading || submitting" @click="refreshCaptcha">
                <img v-if="challenge" :src="challenge.image" alt="图形验证码">
                <span v-else>{{ captchaLoading ? '加载中…' : '点击重试' }}</span>
              </button>
            </div>
            <p v-if="captchaError" class="feedback error" role="status">{{ captchaError }}</p>
          </div>

          <p v-if="feedback.error" class="feedback error" role="alert">{{ feedback.error }}</p>
          <p v-if="feedback.success" class="feedback success" role="status">{{ feedback.success }}</p>

          <button class="submit-button" type="submit" :disabled="submitting">
            <span>{{ submitting ? '正在提交…' : isRegistering ? '注册账号' : '登录 VideoHub' }}</span>
            <ArrowRight aria-hidden="true" />
          </button>
        </form>

        <div class="admin-entry">
          <router-link to="/adminLogin" class="admin-entry-link">管理员登录入口 →</router-link>
        </div>
      </div>
    </section>
  </main>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ArrowRight, CaretRight, Hide, Key, Lock, User, View } from '@element-plus/icons-vue';
import { userCaptchaService, userGetByUserId, userLoginService, userRegisterService } from '@/api/user';
import { useUserInfoStore } from '@/stores/userInfo';

const router = useRouter();
const userInfoStore = useUserInfoStore();
const credentials = reactive({ username: '', password: '' });
const feedback = reactive({ error: '', success: '' });
const isRegistering = ref(false);
const confirmPassword = ref('');
const showPassword = ref(false);
const challenge = ref(null);
const captchaCode = ref('');
const captchaLoading = ref(false);
const captchaError = ref('');
const submitting = ref(false);
let captchaRequest = 0;

onMounted(refreshCaptcha);
onUnmounted(() => { captchaRequest += 1; });

function switchMode(registering) {
  if (registering === isRegistering.value) return;
  isRegistering.value = registering;
  credentials.password = '';
  confirmPassword.value = '';
  showPassword.value = false;
  feedback.error = '';
  feedback.success = '';
  if (!registering) {
    void refreshCaptcha();
  }
}

async function refreshCaptcha() {
  const requestId = ++captchaRequest;
  challenge.value = null;
  captchaCode.value = '';
  captchaError.value = '';
  captchaLoading.value = true;
  try {
    const result = await userCaptchaService();
    if (requestId !== captchaRequest) return;
    if (result.code === 0 && result.data?.captchaId && result.data?.image) {
      challenge.value = result.data;
    } else {
      captchaError.value = result.message || '验证码加载失败，请点击重试。';
    }
  } catch {
    if (requestId === captchaRequest) captchaError.value = '验证码加载失败，请点击重试。';
  } finally {
    if (requestId === captchaRequest) captchaLoading.value = false;
  }
}

async function submit() {
  if (submitting.value) return;
  feedback.error = '';
  feedback.success = '';

  const username = credentials.username.trim();
  const password = credentials.password;
  const registering = isRegistering.value;
  const code = captchaCode.value.trim();
  if (!username || !password.trim()) {
    feedback.error = '请输入用户名和密码。';
    return;
  }

  if (registering) {
    const passwordLength = Array.from(password).length;
    if (Array.from(username).length > 20 || passwordLength < 6 || passwordLength > 20) {
      feedback.error = '用户名最多 20 个字符，密码须为 6–20 个字符。';
      return;
    }
    if (password !== confirmPassword.value) {
      feedback.error = '两次输入的密码不一致。';
      return;
    }
  } else if (!challenge.value || code.length !== 4) {
    feedback.error = challenge.value ? '请输入图片中的 4 位验证码。' : '请先加载图形验证码。';
    return;
  }

  submitting.value = true;
  let loggedIn = false;
  try {
    if (registering) {
      const result = await userRegisterService({ username, password });
      if (result.code !== 0) {
        feedback.error = result.message || '注册失败，请重试。';
        return;
      }
      credentials.username = username;
      switchMode(false);
      feedback.success = '注册成功，请使用新账号登录。';
      return;
    }

    const result = await userLoginService({ username, password, captchaId: challenge.value.captchaId, captchaCode: code });
    if (result.code !== 0) {
      feedback.error = result.message || '登录失败，请重试。';
      return;
    }
    const profile = await userGetByUserId(result.data.userId, { showErrorAlert: false });
    if (profile.code !== 0 || !profile.data) {
      feedback.error = '加载账号资料失败，请重试。';
      return;
    }
    const safeProfile = { ...profile.data };
    delete safeProfile.password;
    userInfoStore.setInfo(safeProfile);
    sessionStorage.setItem('user', JSON.stringify(safeProfile));
    if (safeProfile.mustResetPassword && result.data.roleId !== 4) {
      await router.push({ path: '/PersonalInformation', query: { forceReset: '1' } });
    } else {
      await router.push(result.data.roleId === 4 ? '/adminHome' : '/home');
    }
    loggedIn = true;
  } catch {
    feedback.error = '暂时无法连接服务，请稍后重试。';
  } finally {
    if (!registering && !loggedIn) void refreshCaptcha();
    submitting.value = false;
  }
}
</script>

<style scoped>
:global(body:has(.auth-page)) {
  display: block;
  margin: 0;
}

:global(#app:has(> .auth-page)) {
  display: block;
  max-width: none;
  margin: 0;
  padding: 0;
}

.auth-page,
.auth-page * {
  box-sizing: border-box;
}

.auth-page {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 1fr);
  min-height: 100vh;
  min-height: 100svh;
  color: #17223a;
  background: #f5f7fb;
  font-family: "Segoe UI", "Microsoft YaHei", system-ui, sans-serif;
}

.auth-hero {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 4rem;
  padding: clamp(2rem, 5.2vw, 5.25rem);
  color: #f7faff;
  background:
    linear-gradient(0deg, rgba(4, 13, 29, .88), transparent 63%),
    linear-gradient(130deg, rgba(5, 16, 34, .64), transparent 59%),
    #0b1c32 url('@/assets/auth-cinema.webp') 50% 47% / cover;
}

.brand {
  display: flex;
  align-items: center;
  gap: .8rem;
  font-size: 1.25rem;
  font-weight: 700;
  letter-spacing: -.035em;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 2.4rem;
  height: 2.4rem;
  border: 1px solid #8ea8fb55;
  border-radius: .8rem;
  background: #315fea;
}

.brand-mark svg {
  width: 1.75rem;
  height: 1.75rem;
}

.hero-copy h2 {
  margin: 0;
  font-size: clamp(2.4rem, 4.25vw, 4.7rem);
  font-weight: 750;
  line-height: 1.2;
  letter-spacing: -.045em;
}

.hero-copy p {
  margin: 1.35rem 0 0;
  color: #e1e9f6;
  font-size: clamp(.94rem, 1.25vw, 1.14rem);
  line-height: 1.7;
}

.auth-main {
  display: grid;
  place-items: center;
  padding: clamp(2rem, 5.2vw, 5.5rem);
}

.auth-content {
  width: min(100%, 420px);
}

.mode-switch {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: .3rem;
  width: min(100%, 16rem);
  padding: .3rem;
  border: 1px solid #dce3ef;
  border-radius: .85rem;
  background: #e9eef7;
}

.auth-page button,
.auth-page input {
  font: inherit;
}

.auth-page button:focus-visible {
  outline: 3px solid #587dff;
  outline-offset: 3px;
}

.mode-switch button {
  min-height: 2.55rem;
  border: 0;
  border-radius: .58rem;
  color: #4c5a73;
  background: transparent;
  font-weight: 650;
  cursor: pointer;
}

.mode-switch button[aria-pressed="true"] {
  color: #254ecb;
  background: #fff;
  box-shadow: 0 1px 5px #1a35441a;
}

.form-heading {
  margin: 2.2rem 0 1.75rem;
}

.form-heading h1 {
  margin: 0;
  font-size: clamp(2rem, 3.3vw, 3rem);
  font-weight: 750;
  line-height: 1.18;
  letter-spacing: -.055em;
}

.form-heading p {
  margin: .75rem 0 0;
  color: #55627b;
  font-size: .97rem;
  line-height: 1.6;
}

.auth-form,
.field {
  display: grid;
}

.auth-form {
  gap: 1.12rem;
}

.field {
  gap: .5rem;
}

.field label {
  font-size: .9rem;
  font-weight: 650;
}

.input-wrap {
  display: flex;
  align-items: center;
  min-height: 3.25rem;
  border: 1px solid #d6dfed;
  border-radius: .8rem;
  background: #fff;
}

.input-wrap:focus-within {
  border-color: #4166e5;
  box-shadow: 0 0 0 3px #4166e51f;
}

.input-wrap input {
  flex: 1;
  min-width: 0;
  min-height: 3.1rem;
  padding: .65rem .9rem .65rem 0;
  border: 0;
  border-radius: inherit;
  outline: 0;
  color: #17223a;
  background: transparent;
}

.input-wrap input::placeholder {
  color: #65748e;
}

.field-icon,
.visibility-button svg,
.submit-button svg {
  flex: none;
  width: 1.06rem;
  height: 1.06rem;
}

.field-icon {
  margin: 0 .85rem 0 .95rem;
  color: #667794;
}

.visibility-button {
  display: grid;
  place-items: center;
  align-self: stretch;
  width: 2.85rem;
  border: 0;
  border-radius: .7rem;
  color: #596c8d;
  background: transparent;
  cursor: pointer;
}

.visibility-button:hover {
  color: #254ecb;
}

.submit-button {
  display: flex;
  align-items: center;
  gap: .65rem;
  min-height: 3.1rem;
  border-radius: .8rem;
  cursor: pointer;
}

.captcha-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) clamp(6rem, 32%, 10rem);
  gap: .6rem;
}

.captcha-image {
  display: grid;
  place-items: center;
  min-width: 0;
  padding: 0;
  overflow: hidden;
  border: 1px solid #cddbef;
  border-radius: .8rem;
  color: #294c8f;
  background: #ebf4fa;
  font-size: .85rem;
  cursor: pointer;
}

.captcha-image img {
  display: block;
  width: 100%;
  height: 3.1rem;
  object-fit: contain;
}

.captcha-image:hover:not(:disabled) {
  border-color: #4166e5;
}

.captcha-image:disabled {
  cursor: wait;
}

.submit-button {
  justify-content: center;
  min-height: 3.35rem;
  margin-top: .25rem;
  padding: .8rem 1rem;
  border: 0;
  color: #fff;
  background: #2854d6;
  box-shadow: 0 8px 17px #2854d628;
  font-weight: 650;
}

.submit-button:hover:not(:disabled) {
  background: #1e44b8;
}

.mode-switch button:disabled,
.submit-button:disabled {
  opacity: .65;
  cursor: wait;
}

.feedback {
  margin: 0;
  font-size: .9rem;
  line-height: 1.55;
}

.feedback.error {
  color: #a42639;
}

.feedback.success {
  color: #176455;
}

.admin-entry {
  margin-top: 1.4rem;
  padding-top: 1rem;
  border-top: 1px solid #e2e8f4;
  text-align: center;
}

.admin-entry-link {
  color: #5b6b88;
  font-size: 0.88rem;
  font-weight: 600;
  text-decoration: none;
  transition: color 0.18s ease;
}

.admin-entry-link:hover {
  color: #254ecb;
}

@media (max-width: 740px) {
  .auth-page {
    grid-template-columns: 1fr;
    grid-template-rows: auto 1fr;
  }

  .auth-hero {
    min-height: 13rem;
    gap: 1.5rem;
    padding: 1.5rem;
    background-position: center, center, 50% 43%;
  }

  .hero-copy h2 {
    font-size: clamp(1.65rem, 6.1vw, 2.35rem);
  }

  .hero-copy p {
    margin-top: .55rem;
    font-size: .85rem;
  }

  .auth-main {
    place-items: start center;
    padding: 1.65rem 1.5rem 2.4rem;
  }

  .form-heading {
    margin: 1.4rem 0 1.45rem;
  }
}
</style>
