<template>
    <div class="background"></div>
    <div class="advertising-form">
        <h2 class="title">广告投放</h2>
        <form @submit.prevent="submitForm" class="form">
            <div class="form-group">
                <label for="advertiserName">广告商姓名:</label>
                <input type="text" id="advertiserName" v-model="advertiserName" required class="wide-input">
            </div>
            <div class="form-group">
                <label for="adName">广告名称:</label>
                <input type="text" id="adName" v-model="adName" required class="wide-input">
            </div>
            <div class="form-group">
                <label for="adType">广告形式:</label>
                <select id="adType" v-model="adType" required class="wide-select">
                    <option value="banner">横幅广告</option>
                    <option value="overlay">贴片广告</option>
                    <option value="other">其他</option>
                </select>
            </div>
            <div class="form-group">
                <label for="duration">广告投放时长:</label>
                <select id="duration" v-model="duration" required class="wide-select">
                    <option value="1">1小时</option>
                    <option value="2">2小时</option>
                    <option value="6">半天</option>
                    <option value="12">一天</option>
                    <option value="24">两天</option>
                    <option value="48">四天</option>
                    <option value="72">六天</option>
                    <option value="96">八天</option>
                    <option value="120">十天</option>
                </select>
            </div>
            <div class="form-group">
                <label for="contact">广告商联系方式:</label>
                <input type="text" id="contact" v-model="contact" required class="wide-input">
            </div>
            <div class="form-group">
                <label for="price">预计价格:</label>
                <input type="text" id="price" v-model="price" required class="wide-input">
            </div>
            <div class="form-group">
                <label for="adContent">广告内容:</label>
                <input type="file" id="adContent" class="wide-input" @change="handleFileUpload">
            </div>
            <button type="submit" class="submit-button">提交</button>
        </form>
    </div>
</template>

<style scoped>
.background {
    height: 90px;
    width: 100vw;
    background-image: url("@/assets/img.png");
    background-size: cover;
    position: fixed;
    top: 0;
    left: 0;
    z-index: 100;
}

.advertising-form {
    text-align: center;
    margin-top: 80px;
    font-size: 18px;
    width:95vw;
}

.title {
    color: #4CAF50;
    font-size: 24px;
    margin-bottom: 10px;
}

.form {
    text-align: center;
    border: 1px solid #ccc;
    box-shadow: 0 5px 10px rgba(0, 0, 0, 0.2);
    padding: 20px;
    width: 400px; /* 调整表单宽度 */
    margin: 0 auto;
}

.form-group {
    margin-bottom: 10px;
}

label {
    display: block;
    margin-bottom: 5px;
}

.wide-input,
.wide-select {
    width: 300px; /* 调整输入框宽度 */
    padding: 10px;
    border: 1px solid #ccc;
    border-radius: 5px;
}

.submit-button {
    margin-top: 20px;
    background-color: #cfecd1;
    color: white;
    padding: 10px 20px;
    border: none;
    cursor: pointer;
    font-size: 16px;
}
</style>

<script setup>
import { ref } from 'vue';

const advertiserName = ref('');
const adName = ref('');
const adType = ref('banner');
const duration = ref('1');
const contact = ref('');
const price = ref('');
let adContent = null;

const submitForm = () => {
    const formData = {
        advertiserName: advertiserName.value,
        adName: adName.value,
        adType: adType.value,
        duration: duration.value,
        contact: contact.value,
        price: price.value,
        adContent: adContent
    };
    console.log(formData);
// 这里可以添加表单验证逻辑
};

const handleFileUpload = e => {
    adContent = e.target.files[0];
};
</script>