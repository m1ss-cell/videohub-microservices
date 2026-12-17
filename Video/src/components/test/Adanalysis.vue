<template>
    <div class="container">
        <div class="background-container"></div>
        <div class="report-container">
            <h1>广告分析报告</h1>
            <label for="adSelect">选择广告：</label>
            <select v-model="selectedAd">
                <option v-for="(ad, index) in ads" :key="index" :value="ad.id">
                    {{ ad.name }}
                </option>
            </select>
            <button @click="openAd">打开广告</button>

            <h2>广告播放量</h2>
            <p>选定广告的播放量：{{ selectedAdData.playCount }}次</p>

            <h2>广告播放率</h2>
            <p>播放率：{{ selectedAdData.playRate }}%</p>

            <h2>广告转化率</h2>
            <p>转化率：{{ selectedAdData.conversionRate }}%</p>

            <h2>广告展示</h2>
            <img v-if="showAd" :src="selectedAdData.imagePath" alt="广告图片" />

            <h2>分析报告</h2>
            <p>{{ getAnalysisReport() }}</p>
        </div>
    </div>
</template>

<script setup>
import {computed, ref} from "vue";

const selectedAd = ref("ad1");
const showAd = ref(false);

const ads = [
    {
        id: "ad1",
        name: "广告1",
        playCount: 1000,
        playRate: 10,
        conversionRate: 5,
        imagePath: "src/assets/img_4.png",
    }]
// ... (其他广告对象)

const selectedAdData = computed(() => {
    const ad = ads.find((ad) => ad.id === selectedAd.value);
    return ad ? ad : {};
});

const openAd = () => {
    showAd.value = true;
};

const getPlayRateAnalysis = () => {
    if (selectedAdData.value.playRate <= 20) {
        return "播放率过低，可以再次购买广告位或是增加延长广告位时间";
    } else {
        return "播放率合格，您可以继续选择购买此广告位或是延长广告投放时间";
    }
};

const getConversionRateAnalysis = () => {
    if (selectedAdData.value.conversionRate <= 5) {
        return "广告转换率过低，您可以选择修改广告（换个广告）";
    } else {
        return "恭喜您，您的广告很合适，可以继续选择此广告位";
    }
};

const getAnalysisReport = () => {
    const playRateAnalysis = getPlayRateAnalysis();
    const conversionRateAnalysis = getConversionRateAnalysis();
    return `${playRateAnalysis} ${conversionRateAnalysis}`;
};
</script>


<style>
.container {
    text-align: center;
    line-height: 3; /* 设置行高为字体大小的1.5倍 */
}

.background-container {
    height: 90px;
    width: 100%;
    background-image: url("src/assets/img.png");
    background-size: cover;
    position: fixed;
    top: 0;
    left: -2px;
    z-index: 10;
}

.report-container {
    text-align: center; /* 添加居中属性 */
    border: 1px solid #ccc;
    box-shadow: 0 0 10px rgba(0, 0, 0, 0.3);
    padding: 20px;
    display: inline-block;
    width: 95vw;
    margin-top: 90px; /* 将容器下移20像素 */
    color: rgb(16, 3, 30);
    background-color: rgba(237, 248, 237, 0.98);
}

.container h1 {
    font-size: 24px;
}
.container label,
.container select,
.container button,
.container p {
    font-size: 16px;
    line-height: 1.6;
}
.container img {
    margin: 10px;
}

.container h2 {
    margin: 20px;
}
</style>