<template>
    <div class="background-container">
        <div class="top-background"></div>
        <div class="container">
            <div class="background-image-1 section">
                <h2>广告投放</h2>
                <!-- 这里放置广告投放的内容 -->
            </div>
            <div class="background-image-2 section">
                <h2>广告——数据分析</h2>
                <!-- 这里放置广告点击数据分析的内容 -->
            </div>
            <div class="background-image-3 section">
                <h2>商业合作平台</h2>
                <!-- 这里放置商业合作平台的内容 -->
            </div>
        </div>
    </div>
</template>

<script setup>
// 这里可以放置数据和逻辑处理
</script>

<style scoped>
.background-container {
    position: fixed;
    top: 0;
    left: 0;
    height: 100vh;
    width: 100vw;
    z-index: -1;
}

.top-background {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img.png");
    background-size: cover;
    position: absolute;
    top: 0;
    left: 0;
    z-index: -1;
    /* 其他样式 */
}

.container {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    min-height: 100vh;
}

.background-image-1 {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img_1.png");
    background-size: cover;
    position: relative;
    z-index: -1;
    /* 其他样式 */
}

.background-image-2 {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img_2.png");
    background-size: cover;
    position: relative;
    z-index: -1;
    /* 其他样式 */
}

.background-image-3 {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img_3.png");
    background-size: cover;
    position: relative;
    z-index: -1;
    /* 其他样式 */
}

.section {
    margin: 20px 0;
    padding: 20px;
    border: 1px solid #ccc;
    border-radius: 8px;
    width: 80%;
    max-width: 600px;
    box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
}

.section h2 {
    margin-bottom: 10px;
}
</style>