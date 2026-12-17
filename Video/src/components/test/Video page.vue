<!--<template>-->
<!--    <div>-->
<!--        <div class="background-image"></div>-->

<!--        <div class="main-container">-->
<!--            <div class="video-container">-->
<!--                <video id="videoPlayer" class="video-js vjs-default-skin" controls preload="auto" width="640" height="360">-->
<!--&lt;!&ndash;                    <source src="C:/Users/29905/Desktop/ultralytics-main/predict_img/fire.mp4" type="video/mp4">&ndash;&gt;-->
<!--                    <source src="@/assets/fire.mp4" type="video/mp4">-->
<!--                    &lt;!&ndash; 其他视频格式的源 &ndash;&gt;-->
<!--                </video>-->
<!--            </div>-->

<!--            <div class="comments-section">-->
<!--                <h2>评论</h2>-->
<!--                <ul>-->
<!--                    <li v-for="comment in comments" :key="comment.id">-->
<!--                        {{ comment.text }}-->
<!--                    </li>-->
<!--                </ul>-->
<!--                <input type="text" v-model="newComment" placeholder="发表评论">-->
<!--                <button @click="addComment">提交</button>-->
<!--            </div>-->
<!--            <div class="comments-section">-->
<!--                <h2>弹幕</h2>-->
<!--                <ul>-->
<!--                    <li v-for="comment in comments" :key="comment.id">-->
<!--                        {{ comment.text }}-->
<!--                    </li>-->
<!--                </ul>-->
<!--                <input type="text" v-model="newComment" placeholder="发表弹幕">-->
<!--                <button @click="addComment">提交</button>-->
<!--            </div>-->
<!--        </div>-->
<!--    </div>-->
<!--</template>-->

<!--<script setup>-->
<!--import videojs from 'video.js';-->
<!--import 'video.js/dist/video-js.css';-->
<!--import { ref } from 'vue';-->

<!--const comments = ref([]);-->
<!--const newComment = ref('');-->

<!--const player = videojs('videoPlayer');-->
<!--player.on('timeupdate', handleTimeUpdate);-->

<!--function handleTimeUpdate(event) {-->
<!--    // 处理弹幕逻辑-->
<!--    // 在这里根据当前播放时间显示相关弹幕-->
<!--}-->

<!--function addComment() {-->
<!--    if (newComment.value) {-->
<!--        const comment = {-->
<!--            id: Date.now(),-->
<!--            text: newComment.value-->
<!--        };-->
<!--        comments.value.push(comment);-->
<!--        newComment.value = '';-->
<!--    }-->
<!--}-->
<!--</script>-->


<!--<style>-->
<!--.background-image {-->
<!--    height: 90px;-->
<!--    width: 100vw;-->
<!--    background-image: url('src/assets/img.png');-->
<!--    background-size: cover;-->
<!--    position: fixed;-->
<!--    top: 0;-->
<!--    left: 0;-->
<!--    z-index: -1;-->
<!--}-->

<!--.main-container {-->
<!--    display: flex;-->
<!--    flex-direction: column;-->
<!--    align-items: center;-->
<!--    margin-top: 50px;-->
<!--}-->

<!--.video-container {-->
<!--    margin-bottom: 20px;-->
<!--}-->

<!--.comments-section {-->
<!--    width: 640px;-->
<!--}-->
<!--</style>-->
<template>
    <div>
        <div class="background-image"></div>

        <div class="main-container">
            <div class="video-container">
                <!-- 使用 ref 获取视频元素的引用 -->
                <video ref="videoPlayer" class="video-js vjs-default-skin" controls preload="auto" width="640" height="360">
                    <source src="@/assets/fire.mp4" type="video/mp4">
                </video>
            </div>

            <div class="comments-section">
                <h2>评论</h2>
                <ul>
                    <li v-for="comment in comments" :key="comment.id">
                        {{ comment.text }}
                    </li>
                </ul>
                <input type="text" v-model="newComment" placeholder="发表评论">
                <button @click="addComment('comment')">提交</button>
            </div>

            <div class="danmu-section">
                <h2>弹幕</h2>
                <ul>
                    <li v-for="danmu in danmus" :key="danmu.id">
                        {{ danmu.text }}
                    </li>
                </ul>
                <input type="text" v-model="newDanmu" placeholder="发表弹幕">
                <button @click="addComment('danmu')">提交</button>
            </div>
        </div>
    </div>
</template>

<script setup>
import videojs from 'video.js';
import 'video.js/dist/video-js.css';
import { ref, onMounted } from 'vue';

const comments = ref([{
    id:1,
    text:"666"
}]);
const danmus = ref([]);
const newComment = ref('');
const newDanmu = ref('');

// 使用 ref 获取视频元素的引用
const videoPlayer = ref(null);

onMounted(() => {
    // 在 onMounted 钩子中初始化 videojs
    const player = videojs(videoPlayer.value);
    player.on('loadeddata', () => {
        player.on('timeupdate', handleTimeUpdate);
    });
});

function handleTimeUpdate(event) {
    // 处理弹幕逻辑
    // 在这里根据当前播放时间显示相关弹幕
}

function addComment(type) {
    const commentText = type === 'comment' ? newComment.value : newDanmu.value;
    if (commentText) {
        const comment = {
            id: Date.now(),
            text: commentText,
        };
        if (type === 'comment') {
            comments.value.push(comment);
            newComment.value = '';
        } else {
            danmus.value.push(comment);
            newDanmu.value = '';
        }
    }
}
</script>

<style>
.background-image {
    height: 90px;
    width: 100vw;
    background-image: url('@/assets/img.png');
    background-size: cover;
    position: fixed;
    top: 0;
    left: 0;
    z-index: -1;
}

.main-container {
    display: flex;
    flex-direction: column;
    align-items: center;
    margin-top: 50px;
}

.video-container {
    margin-bottom: 20px;
}

.comments-section,
.danmu-section {
    width: 640px;
}

.comments-section {
    margin-bottom: 20px;
}

.danmu-section {
    margin-bottom: 20px;
}
</style>
