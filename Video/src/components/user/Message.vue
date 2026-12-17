<template>
    <div id="comment">
        <div class="background-image"></div>
        <h1 class="title">
            <img alt="Vue logo" style="width: 50px" src="@/assets/comment.svg" />
            消息
        </h1>
        <div class="comment-container">
            <div class="comment-wrapper" v-for="(comment, index) in comments" :key="index">
                <div class="comment">
                    <div class="comment-header">
                        <div class="avatar-container">
                            <img :src="comment.avatar" alt="头像" class="avatar" />
                        </div>
                        <span class="nickname">{{ comment.nickname }}</span>
                    </div>
                    <div class="comment-content">{{ comment.content }}</div>
                </div>
                <div v-for="(reply, replyIndex) in comment.replies" :key="replyIndex" class="reply">
                    <div class="reply-header">
                        <div class="avatar-container">
                            <img :src="reply.avatar" alt="头像" class="avatar" />
                        </div>
                        <span class="nickname">{{ reply.nickname }}</span>
                    </div>
                    <div class="reply-content">{{ reply.content }}</div>
                </div>
            </div>
        </div>
    </div>
</template>

<script setup>
const comments = [
    {
        nickname: "消息1",
        avatar: "src/assets/img_1.png",
        content: "你有一条新消息",
        showReply: false,
        replyContent: "",
        replies: [],
    },
    {
        nickname: "消息2",
        avatar: "src/assets/green.png",
        content: "你有一条新消息",
        showReply: false,
        replyContent: "",
        replies: [],
    },
    {
        nickname: "消息3",
        avatar: "src/assets/img_12.png",
        content: "你有一条新消息",
        showReply: false,
        replyContent: "",
        replies: [],
    },
];

</script>

<style scoped>
.background-image {
    position: fixed;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    background-image: url("@/assets/comment.jpg");
    background-size: cover;
    background-position: center;
    z-index: -1;
}
#comment {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    height: 100vh;
}
.comment-container {
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    height: 100vh;
}
.title img {
    margin-right: 10px;
}
.title {
    display: flex;
    align-items: center;
    position: fixed;
    top: 70px;
}
.comment-wrapper {
    width: 600px;
    margin-bottom: 50px;
    border: 2px dashed #ddd;
    padding: 10px;
    border-radius: 5px;
    background-color: rgba(255, 255, 255, 0.8);
}

.comment {
    margin-bottom: 10px;
}

.comment-header {
    display: flex;
    align-items: center;
    margin-bottom: 10px;
}

.avatar-container {
    width: 30px;
    height: 30px;
    border-radius: 50%;
    overflow: hidden;
    margin-right: 10px;
}

.avatar {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.nickname {
    font-size: 14px;
    font-weight: bold;
}

.comment-content {
    margin-bottom: 10px;
}

.reply {
    margin-top: 10px;
    padding: 5px 10px;
    border: 2px solid #ddd;
    border-radius: 5px;
    background-color: rgba(255, 255, 255, 0.9);
}

.reply-header {
    display: flex;
    align-items: center;
    margin-bottom: 5px;
}

.reply-content {
}

</style>
