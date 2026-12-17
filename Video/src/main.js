import { createApp } from 'vue';
import App from './App.vue';
import router from '@/router';
import ElementPlus from 'element-plus';
import 'element-plus/dist/index.css';
import locale from 'element-plus/dist/locale/zh-cn';
import { createPinia } from 'pinia';
import { createPersistedState } from 'pinia-persistedstate-plugin';
import { sanitizeStoredCredentials } from '@/stores/userInfo';

// 清理旧版浏览器缓存中可能遗留的明文密码字段
sanitizeStoredCredentials();

const persist = createPersistedState();
const pinia = createPinia();
pinia.use(persist);
const app = createApp(App);
app.use(pinia);
app.use(router);
app.use(ElementPlus, { locale });

app.mount('#app');
