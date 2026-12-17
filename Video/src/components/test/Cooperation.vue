<template>
    <div class="container">
        <div class="background-image"></div>

        <div class="section-wrapper">
            <h1>广告商与商业合作平台</h1>

            <label for="partnerSelect">选择需要合作的企业或内容创作者：</label>
            <select v-model="selectedPartner" id="partnerSelect">
                <option v-for="(partner, index) in partners" :key="index" :value="partner.name">
                    {{ partner.name }}
                </option>
            </select>
            <br>
            <label for="cooperationSelect">选择合作方式：</label>
            <select v-model="selectedCooperation" id="cooperationSelect">
                <option v-for="(cooperation, index) in cooperations" :key="index" :value="cooperation.name">
                    {{ cooperation.name }}
                </option>
            </select>
        </div>
        <h2>对话方式</h2>

        <div class="dialog-container">
            <div class="phone" @click="openPhoneDialog()">
                <img src="./assets/img_9.png" alt="电话">
                <span>电话</span>
            </div>
            <div class="email" @click="openEmailDialog()">
                <img src="./assets/img_10.png" alt="电子邮箱">
                <span>电子邮箱</span>
            </div>
            <div class="sms" @click="openSmsDialog()">
                <img src="./assets/img_11.png" alt="短信">
                <span>短信</span>
            </div>
        </div>

        <div class="dialog-background" v-if="dialogIsOpen" @click="closeDialog()"></div>
        <div class="dialog" v-if="dialogIsOpen">
            <h2>{{ dialogTitle }}</h2>
            <div class="dialog-content">
                <span v-if="dialogType === 'phone'">是否拨打电话：</span>
                <input
                    v-if="dialogType === 'email'"
                    type="text"
                    placeholder="发送者邮箱"
                    v-model="senderEmail"
                />
                <input
                    v-if="dialogType === 'email'"
                    type="text"
                    placeholder="接收者邮箱"
                    v-model="receiverEmail"
                />
                <textarea
                    v-if="dialogType === 'email'"
                    cols="30"
                    rows="10"
                    placeholder="邮件正文"
                    v-model="emailContent"
                ></textarea>
                <input
                    v-if="dialogType === 'sms'"
                    type="text"
                    placeholder="接收者手机号码"
                    v-model="smsRecipient"
                />
                <textarea
                    v-if="dialogType === 'sms'"
                    cols="30"
                    rows="10"
                    placeholder="短信内容"
                    v-model="smsContent"
                ></textarea>
            </div>
            <div class="dialog-buttons">
                <button @click="closeDialog()">取消</button>
                <button @click="confirmDialog()">确定</button>
            </div>
        </div>
    </div>
</template>

<script setup>
export default {
    data() {
        return {
            selectedPartner: "",
            selectedCooperation: "",
            partners: [
                { name: "企业A" },
                { name: "企业B" },
                { name: "企业C" },
                { name: "内容创作者A" },
                { name: "内容创作者B" },
            ],
            cooperations: [
                { name: "授权" },
                { name: "持股" },
                { name: "价格" },
            ],
            dialogIsOpen: false,
            dialogType: "",
            dialogTitle: "",
            senderEmail: "",
            receiverEmail: "",
            emailContent: "",
            smsRecipient: "",
            smsContent: "",
        };
    },
    methods: {
        openPhoneDialog() {
            this.dialogIsOpen = true;
            this.dialogType = "phone";
            this.dialogTitle = "是否拨打电话？";
        },
        openEmailDialog() {
            this.dialogIsOpen = true;
            this.dialogType = "email";
            this.dialogTitle = "发送电子邮件";
        },
        openSmsDialog() {
            this.dialogIsOpen = true;
            this.dialogType = "sms";
            this.dialogTitle = "发送短信";
        },
        closeDialog() {
            this.dialogIsOpen = false;
            this.senderEmail = "";
            this.receiverEmail = "";
            this.emailContent = "";
            this.smsRecipient = "";
            this.smsContent = "";
        },
        confirmDialog() {
            if (this.dialogType === "phone") {
                alert(`正在拨打电话给${this.selectedPartner}...`);
            } else if (this.dialogType === "email") {
                alert(
                    `邮件已发送：\n发件人：${this.senderEmail}\n收件人：${this.receiverEmail}\n内容：${this.emailContent}`
                );
            } else if (this.dialogType === "sms") {
                alert(`短信已发送：\n收件人：${this.smsRecipient}\n内容：${this.smsContent}`);
            }

            this.closeDialog();
        },
    },
};
</script>

<style scoped>
.container {
    line-height: 4;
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
.background-image {
    height: 90px;
    width: 100%;
    background-image: url("src/assets/img.png");
    background-size: cover;
    position: fixed;
    top: 0;
    left: 0;
    right: 0;
    z-index: -1;
}

.container h1 {
    font-size: 24px;
}
.container h2
.container .dialog,
.container .dialog-buttons button,
.container .dialog-content input,
.container .dialog-content textarea {
    font-size: 16px;
    line-height: 1.6;
}

.dialog-background {
    position: fixed;
    top: 0;
    left: 0;
    width: 100vw;
    height: 100vh;
    background-color: rgba(0, 0, 0, 0.5);
    z-index: 100;
}

.dialog {
    position: fixed;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
    background-color: #fff;
    padding: 20px;
    z-index: 101;
    border: 1px solid #ccc;
    box-shadow: 0 0 10px rgba(0, 0, 0, 0.3);
}

.dialog h2 {
    margin-bottom: 10px;
}

.dialog-buttons {
    text-align: right;
    margin-top: 20px;
}

.dialog-buttons button {
    margin-left: 10px;
}

.dialog-container {
    display: flex;
    justify-content: space-around; /* 修改为均匀分布 */
}

.phone,
.email,
.sms {
    width: 80px; /* 调整图标大小 */
    height: 80px; /* 调整图标大小 */
    border-radius: 50%; /* 圆形 */
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    margin: 10px;
    margin-top: 60px;
}

.phone img,
.email img,
.sms img {
    width: 60px; /* 调整图片大小 */
    height: 60px; /* 调整图片大小 */
    border-radius: 50%; /* 圆形 */
    object-fit: cover; /* 图片填充整个圆形 */
}
</style>