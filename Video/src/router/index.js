// router/index.js
import { createRouter, createWebHistory } from 'vue-router';
import CommunityManagement from '../components/admin/CommunityManagement.vue';
import UserManagement from '../components/admin/UserManagement.vue';
import PermissionManagement from '../components/admin/PermissionManagement.vue';
import data from "../components/creator/data.vue";
import comment from "../components/creator/comment.vue";
import upload from "../components/creator/upload.vue";
import login from "../components/common/login.vue"
import AdminLogin from "../components/admin/AdminLogin.vue"
import adminHome from "../views/adminHome.vue";
import CreatHome from "@/components/creator/CreatHome.vue";

import Advertiser from '../components/ad/Advertiser.vue';
import Placements from '../components/ad/Placements.vue';
import Adanalysis from '../components/ad/Adanalysis.vue';
import Cooperation from '../components/ad/Cooperation.vue';
import Placement from '../components/ad/Placement.vue';
import Homepage from "../components/user/Homepage.vue";
import PersonalInformation from "../components/user/PersonalInformation.vue";
import Message from "../components/user/Message.vue";
import Videopage from "../components/user/Videopage.vue";
import Test from "@/components/Test.vue";
import ChangeAvatar from "@/components/user/ChangeAvatar.vue";
import Im from "@/components/Im.vue"
import MyVideo from "@/components/creator/MyVideo.vue";
import MyAdvertisement from "@/components/ad/MyAdvertisement.vue";
const routes = [
    {
        path: '/',
        name: '/login',
        component: login,
    },{
        path: '/test',
        component: Test
    },
    {
        path: '/myVideo',
        component: MyVideo
    },
    {
      path: '/changeAvatar',
      redirect: { path: '/PersonalInformation', query: { openAvatar: '1' } }
    },{
        path: '/im',
        component: Im

    },
    {
        path: '/myAdvertisement',
        component: MyAdvertisement
    },
    {
        path: '/adminLogin',
        name: 'adminLogin',
        component: AdminLogin,
    },
    {
        path: '/adminHome',
        name: '/adminHome',
        component: adminHome,
        redirect: '/adminHome/CommunityManagement',
        children:[

            {
                path: 'CommunityManagement',
                name: 'CommunityManagement',
                component: CommunityManagement,
    },

            {
                path: 'user',
                name: 'UserManagement',
                component: UserManagement,
            },
         {
        path: 'permission',
        name: 'PermissionManagement',
        component: PermissionManagement,
    }]},
    {
        path: '/CreatHome',
        name: 'CreatHome',
        component: CreatHome,
    },
    {
        path: '/data',
        name: 'data',
        component: data,
    },
    {
        path: '/comment',
        name: 'comment',
        component: comment,
    },
    {
        path: '/upload',
        name: 'upload',
        component: upload,
    },
    {
        path: '/Advertiser',
        name: 'Advertiser',
        component: Advertiser,
    },
    {
        path: '/Placements',
        name: 'Placements',
        component: Placements,
    },
    {
        path: '/Adanalysis',
        name: 'Adanalysis',
        component: Adanalysis,
    },
    {
        path: '/Cooperation',
        name: 'Cooperation',
        component: Cooperation,
    },
    {
        path: '/Placement',
        name: 'Placement',
        component: Placement,
    },
    {
        path: '/home',
        name: 'home',
        component: Homepage,
    },
    {
        path: '/PersonalInformation',
        name: 'PersonalInformation',
        component: PersonalInformation,
    },
    {
        path: '/Message',
        name: 'Message',
        component: Message,
    },
    {
        path: '/Videopage',
        name: 'Videopage',
        component: Videopage,
    },
];

import { useUserInfoStore } from '@/stores/userInfo';

const router = createRouter({
    history: createWebHistory(),
    routes,
});

const PUBLIC_PATHS = new Set(['/', '/adminLogin', '/home', '/Videopage', '/test']);

function getCurrentCachedUser() {
    try {
        const store = useUserInfoStore();
        if (store?.info?.userId) {
            return store.info;
        }
    } catch {
        // Fallback to storage if Pinia is not active yet
    }
    for (const key of ['pinia-user', 'user']) {
        try {
            const raw = localStorage.getItem(key);
            if (raw) {
                const parsed = JSON.parse(raw);
                const candidate = parsed?.info || parsed;
                if (candidate?.userId) return candidate;
            }
        } catch {
            // Ignore
        }
    }
    try {
        const rawSession = sessionStorage.getItem('user');
        if (rawSession) {
            const parsed = JSON.parse(rawSession);
            if (parsed?.userId) return parsed;
        }
    } catch {
        // Ignore
    }
    return {};
}

router.beforeEach((to) => {
    const user = getCurrentCachedUser();

    if (to.path.startsWith('/adminHome')) {
        if (!user.userId || user.roleId !== 4) {
            return { path: '/adminLogin' };
        }
        return true;
    }

    if (!PUBLIC_PATHS.has(to.path) && !user.userId) {
        return { path: '/' };
    }
    return true;
});

export default router;
