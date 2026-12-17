import { defineStore } from "pinia";
import { ref } from "vue";

export function stripSensitiveUserFields(raw) {
  if (!raw || typeof raw !== "object") return {};
  const { password, ...safe } = raw;
  return safe;
}

export function sanitizeStoredCredentials() {
  for (const key of ["pinia-user", "user"]) {
    try {
      const rawLocal = localStorage.getItem(key);
      if (rawLocal) {
        const parsed = JSON.parse(rawLocal);
        if (parsed && typeof parsed === "object") {
          let changed = false;
          if ("password" in parsed) {
            delete parsed.password;
            changed = true;
          }
          if (parsed.info && typeof parsed.info === "object" && "password" in parsed.info) {
            delete parsed.info.password;
            changed = true;
          }
          if (changed) {
            localStorage.setItem(key, JSON.stringify(parsed));
          }
        }
      }
    } catch {
      // Ignore malformed legacy localStorage
    }
  }

  try {
    const rawSession = sessionStorage.getItem("user");
    if (rawSession) {
      const parsed = JSON.parse(rawSession);
      if (parsed && typeof parsed === "object" && "password" in parsed) {
        delete parsed.password;
        sessionStorage.setItem("user", JSON.stringify(parsed));
      }
    }
  } catch {
    // Ignore malformed legacy sessionStorage
  }
}

export const useUserInfoStore = defineStore(
  "user",
  () => {
    const info = ref({});

    function setInfo(newInfo) {
      info.value = stripSensitiveUserFields(newInfo);
    }

    function removeInfo() {
      info.value = {};
      try {
        sessionStorage.removeItem("user");
      } catch {
        // Ignore storage errors
      }
    }

    return { info, setInfo, removeInfo };
  },
  {
    persist: true,
  }
);
