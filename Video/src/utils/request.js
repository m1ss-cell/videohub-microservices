import axios from 'axios';
import { ElMessage } from 'element-plus';
import router from '@/router';
import { useUserInfoStore } from '@/stores/userInfo';

const baseURL = '/api';
const instance = axios.create({
  baseURL,
  withCredentials: true,
});

instance.interceptors.response.use(
  (result) => {
    return result.data;
  },
  (err) => {
    const status = err?.response?.status;
    const serverMsg = err?.response?.data?.message;

    if (status === 401) {
      try {
        const store = useUserInfoStore();
        store.removeInfo();
      } catch {
        // Store might not be initialized yet
      }
      if (err.config?.showErrorAlert !== false) {
        ElMessage.warning(serverMsg || '登录状态已失效，请重新登录');
      }
      const currentPath = router.currentRoute.value?.path || '';
      if (currentPath.startsWith('/adminHome')) {
        router.push('/adminLogin');
      } else if (currentPath !== '/' && currentPath !== '/adminLogin') {
        router.push('/');
      }
      return Promise.reject(err);
    }

    if (status === 403) {
      const msg = serverMsg || '无权限执行此操作';
      if (err.config?.showErrorAlert !== false) {
        ElMessage.error(msg);
      }
      if (msg.includes('冻结')) {
        try {
          const store = useUserInfoStore();
          store.removeInfo();
        } catch {
          // Ignore
        }
        router.push('/');
      }
      return Promise.reject(err);
    }

    if (err.config?.showErrorAlert !== false) {
      ElMessage.error(serverMsg || '服务异常，请稍后重试');
    }
    return Promise.reject(err);
  }
);

export default instance;
