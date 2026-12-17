<template>
    <div id="app">
        <div class="container">
            <h2>Personal Information</h2>
            <div class="avatar-container">
                <label for="avatar" class="avatar-label">Avatar:</label>
                <div class="avatar">
                    <img :src="avatarUrl" alt="-Upload" class="avatar-img">
                    <input type="file" id="avatar" class="avatar-input" @change="onAvatarChange">
                </div>
            </div>
            <div class="form-group">
                <label for="name" class="form-label">Name:</label>
                <input type="text" id="name" v-model="credentials.username" class="form-input" required>
            </div>
            <div class="form-group">
                <label for="password" class="form-label">Password:</label>
                <input type="password" id="password" v-model="credentials.password" class="form-input" required>
            </div>
            <div class="form-group">
                <label class="form-label">Permissions:</label>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.infoVisible">
                        Allow others to see my information
                    </label>
                </div>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.favoritesVisible">
                        Allow others to see my favorites
                    </label>
                </div>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.addFriendByPhone">
                        Allow others to add me as a friend by phone number
                    </label>
                </div>
            </div>
            <div class="form-group">
                <label for="role" class="form-label">Role:</label>
                <select id="role" v-model="credentials.role" class="form-select">
                    <option value="normal">Normal User</option>
                    <option value="uploader">Uploader User</option>
                    <option value="advertiser">Advertiser</option>
                    <option value="admin">Platform Administrator</option>
                </select>
            </div>
            <div class="user-stats">
                <div class="user-stat">
                    <strong>Following:</strong> 500
                </div>
                <div class="user-stat">
                    <strong>Followers:</strong> 1000
                </div>
            </div>
            <div class="form-group">
                <label class="form-label">Fan Management:</label>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.addFriendByFans">
                        Allow fans to add me as a friend
                    </label>
                </div>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.messageByFans">
                        Allow fans to send me messages
                    </label>
                </div>
                <div>
                    <label>
                        <input type="checkbox" v-model="credentials.permissions.giftByFans">
                        Allow fans to send me gifts
                    </label>
                </div>
            </div>
            <div class="form-button-container">
                <button @click="register" class="form-button">Save</button>
            </div>
        </div>
    </div>
</template>

<script setup>
import { ref } from 'vue';

const credentials = ref({
    role: '',
    username: '',
    password: '',
    permissions: {
        infoVisible: false,
        favoritesVisible: false,
        addFriendByPhone: false,
        addFriendByFans: false,
        messageByFans: false,
        giftByFans: false
    }
});

const avatarUrl = ref('');

function onAvatarChange(event) {
    const file = event.target.files[0];
    if (file) {
        const reader = new FileReader();
        reader.onload = (event) => {
            avatarUrl.value = event.target.result;
        };
        reader.readAsDataURL(file);
    }
}

function register() {
    if (validateForm()) {
        console.log('Registration successful!', credentials.value, avatarUrl.value);
        console.log('Permissions:', credentials.value.permissions);
        // 处理注册逻辑
        // 实际应用中，这里会是发送请求到服务器的代码
        // 根据选择的角色和权限，可能需要向不同的API端点发送请求
    }
}

function validateForm() {
    if (credentials.value.username.trim() === '') {
        alert('Please enter a valid name.');
        return false;
    }
    if (credentials.value.password.trim() === '') {
        alert('Please enter a valid password.');
        return false;
    }
    return true;
}
</script>

<style scoped>
#app {
    font-family: Arial, sans-serif;
    color: #10031f;
    display: flex;
    justify-content: center;
    align-items: center;
    min-height: 100vh;
}

.container {
    background-color: rgba(237, 248, 237, 0.98);
    border-radius: 5px;
    box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);
    padding: 40px;
    width: 500px;
    position: absolute;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
}

.avatar-container {
    display: flex;
    flex-direction: column;
    align-items: center;
    margin-bottom: 20px;
}

.avatar-label {
    font-weight: bold;
    margin-bottom: 5px;
}

.avatar {
    position: relative;
    width: 100px;
    height: 100px;
    border-radius: 50%;
    overflow: hidden;
    cursor: pointer;
    border: 2px solid black;
}

.avatar-img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.avatar-input {
    position: absolute;
    top: 0;
    left: 0;
    opacity: 0;
    width: 100%;
    height: 100%;
    cursor: pointer;
}

.form-group {
    margin-bottom: 15px;
    width: 100%;
}

.form-label {
    display: block;
    font-weight: bold;
    margin-bottom: 5px;
}

.form-input,
.form-select {
    width: 100%;
    padding: 8px;
    border: 1px solid #ccc;
    border-radius: 3px;
}

.user-stats {
    margin-top: 20px;
    display: flex;
    justify-content: space-between;
}

.user-stat {
    font-weight: bold;
}

.form-button-container {
    display: flex;
    justify-content: center;
    margin-top: 15px;
}

.form-button {
    color: #10031e;
    border: none;
    padding: 10px 20px;
    border-radius: 3px;
    cursor: pointer;
}
</style>