<template>
    <div id="app">
        <div class="background-image"></div>
        <div class="container">
            <h2>Registration Form</h2>
            <div class="form-group">
                <label for="name" class="form-label">Name:</label>
                <input type="text" id="name" v-model="credentials.username" class="form-input" required>
            </div>
            <div class="form-group">
                <label for="gender" class="form-label">Gender:</label>
                <select id="gender" v-model="credentials.gender" class="form-select">
                    <option value="male">Male</option>
                    <option value="female">Female</option>
                </select>
            </div>
            <div class="form-group">
                <label for="password" class="form-label">Password:</label>
                <input type="password" id="password" v-model="credentials.password" class="form-input" required>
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
            <div class="form-button-container">
                <button @click="register" class="form-button">Register</button>
            </div>
        </div>
    </div>
</template>
<script setup>
export default {
    data() {
        return {
            credentials: {
                role: "",
                username: "",
                password: "",
                gender: "male",
            },
        };
    },
    methods: {
        register() {
            if (this.validateForm()) {
                console.log("Registration successful!", this.credentials);
// 处理注册逻辑
// 实际应用中，这里会是发送请求到服务器的代码
// 根据选择的角色，可能需要向不同的API端点发送请求
            }
        },
        validateForm() {
            if (this.credentials.username.trim() === "") {
                alert("Please enter a valid name.");
                return false;
            }
            if (this.credentials.password.trim() === "") {
                alert("Please enter a valid password.");
                return false;
            }
            return true;
        },
    },
};
</script>
<style scoped>
#app {
    font-family: Arial, sans-serif;
    color: #fd6599;
    display: flex;
    justify-content: center;
    align-items: center;
    min-height: 100vh;
    position: relative;
}

.background-image {
    position: fixed;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    background-image: url('src/assets/pinkstar.png');
    background-size: cover;
    background-position: center;
    z-index: -1;
}
.container {
    background-color: rgba(255, 255, 255, 0.8);
    border-radius: 5px;
    box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);
    padding: 40px; /* 调整内边距 */
    position: absolute;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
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

.form-input {
    width: 100%;
    padding: 8px;
    border: 1px solid #ccc;
    border-radius: 3px;
}

.form-select {
    width: 100%;
    padding: 8px;
    border: 1px solid #ccc;
    border-radius: 3px;
}
.form-button-container {
    display: flex;
    justify-content: center;
    margin-top: 15px;
}

.form-button {
    color: #fd6599;
    border: none;
    padding: 10px 20px;
    border-radius: 3px;
    cursor: pointer;
}
</style>