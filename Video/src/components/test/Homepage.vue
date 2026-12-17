<template>
    <div class="container">
        <!-- 背景图片 -->
        <div class="background-image"></div>

        <!-- 搜索框 -->
        <div class="search-bar">
            <input type="text" v-model="searchKeyword" placeholder="Search Videos" />
            <button @click="search">Search</button>
        </div>

        <!-- 推荐视频列表 -->
        <div class="recommendations">
            <h2>Recommended Videos</h2>
            <div class="video-list">
                <div class="video" v-for="video in videos" :key="video.id">
                    <img class="thumbnail" :src="video.thumbnail" alt="Thumbnail" />
                    <div class="video-title">{{ video.title }}</div>
                    <div class="video-views">{{ video.views }} views</div>
                </div>
            </div>
        </div>

        <!-- 右上角用户头像和个人页面 -->
        <div class="user-info">
            <button class="logout-button" @click="logout">Personal</button>
        </div>

        <!-- 右侧边栏 -->
        <div class="sidebar" v-show="showSidebar">
            <h3>Notifications</h3>
            <ul>
                <li v-for="notification in notifications" :key="notification.id">{{ notification.text }}</li>
            </ul>
        </div>

        <!-- 控制显示侧边栏按钮 -->
        <div class="show-sidebar-button" @click="toggleSidebar">Notification System</div>
    </div>
</template>

<script setup>
import { ref } from 'vue';

// 推荐视频列表
const videos = ref([
    {
        // id: 1,
        // title: "Video Title 2",
        // views: 2000,
        // thumbnail: "https://via.placeholder.com/150x100",
        id: 1,
        title: "北京天安门",
        views: 2000,
        thumbnail: "https://img0.baidu.com/it/u=279857245,3909292793&fm=253&fmt=auto&app=138&f=JPEG?w=625&h=500",
    },
    {
        id: 2,
        title: "Video Title 2",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 3,
        title: "Video Title 3",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 4,
        title: "Video Title 4",
        views: 1000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 5,
        title: "Video Title 5",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 6,
        title: "Video Title 6",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 7,
        title: "Video Title 7",
        views: 1000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 8,
        title: "Video Title 8",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 9,
        title: "Video Title 9",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 10,
        title: "Video Title 10",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 11,
        title: "Video Title 11",
        views: 1000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 12,
        title: "Video Title 12",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 13,
        title: "Video Title 13",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 14,
        title: "Video Title 14",
        views: 1000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 15,
        title: "Video Title 15",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 16,
        title: "Video Title 16",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 17,
        title: "Video Title 17",
        views: 1000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 18,
        title: "Video Title 18",
        views: 2000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
    {
        id: 19,
        title: "Video Title 19",
        views: 3000,
        thumbnail: "https://via.placeholder.com/150x100",
    },
]);

// 搜索关键词
const searchKeyword = ref('');

// 通知列表
const notifications = ref([
    { id: 1, text: "New video uploaded" },
    { id: 2, text: "You have a new message" },
    { id: 3, text: "Reminder: Live stream tonight" }
]);

// 是否显示侧边栏
const showSidebar = ref(false);

// 登出逻辑
const logout = () => {
    // 实现登出逻辑
};

// 搜索视频
const search = () => {
    // 实现搜索逻辑
};
const toggleSidebar = () => {
    showSidebar.value = !showSidebar.value;
};
</script>

<style scoped>
.container {
    height: 100%;
    width: 100vw;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    position: relative;
}

/* 背景图片样式 */
.background-image {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img.png");
    background-size: cover;
    position: fixed;
    top: 0;
    left: 0;
    z-index: -1;
}

/* 搜索框样式 */
.search-bar {
    position: fixed;
    top: 10px;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    justify-content: center;
    align-items: center;
    margin-top: 20px;
    z-index: 2;
}
input[type="text"] {
    padding: 10px;
    border-radius: 20px;
    border: none;
    font-size: 16px;
    width: 300px;
    margin-right: 10px;
}
button {
    padding: 10px 20px;
    border-radius: 20px;
    border: none;
    background-color: rgba(255, 255, 255, 0.8);
    color: #333;
    cursor: pointer;
}

/* 推荐视频列表样式 */
.recommendations {
    margin-top: 100px;
    text-align: center;
    z-index: -10;
    position: relative;
}
.video-list {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: 20px;
    z-index: -10;
    position: relative;
}
.video {
    width: 150px;
    height: 200px;
    position: relative;
    cursor: pointer;
}
.thumbnail {
    width: 150px;
    height: 100px;
    object-fit: cover;
}
.video-title {
    position: absolute;
    bottom: 0;
    width: 100%;
    background-color: rgba(0, 0, 0, 0.7);
    color: #fff;
    font-weight: bold;
    padding: 5px;
    box-sizing: border-box;
}
.video-views {
    font-size: 12px;
    color: #ccc;
}

/* 用户头像和个人页面样式 */
.user-info {
    position: fixed;
    top: 10px;
    right: 10px;
    z-index: 2;
}
.logout-button {
    cursor: pointer;
    color: #10031e;
}
.sidebar {
    position: fixed;
    top: 50px;
    left: 10px;
    width: 200px;
    background-color: #f4f4f4;
    padding: 10px;
    border: 1px solid #ccc;
}

.sidebar h3 {
    margin-bottom: 10px;
}

.sidebar ul {
    padding: 0;
    list-style: none;
}

.sidebar li {
    margin-bottom: 5px;
}

.content {
    margin-left: 220px;
}

.show-sidebar-button {
    position: fixed;
    top: 10px;
    left: 10px;
    z-index: 2;
    cursor: pointer;
    color: #fcfaff;
    font: bold 16px/1 sans-serif; /* 简化字体相关的设置 */
}
</style>