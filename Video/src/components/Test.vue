<template>
    <p>TEST</p>
    <div class="demo-progress">
        <el-progress :text-inside="true" :stroke-width="26" :percentage="percent" />
        <button @click="completeLoading">Complete Loading</button>

    </div>

</template>
<script setup>
import {onBeforeUnmount, onMounted, ref} from "vue";
const percent=ref(0)
let intervalId=null
let elapsedTime = 0;
onMounted(()=>{
    //   intervalId=setInterval(() => {
    //       if(percent.value<99){
    //           if (elapsedTime < 5) {
    //               // 在前五秒内，每秒增加10%
    //               percent.value += 10;
    //           } else if (elapsedTime<13){
    //               // 在后面，每秒增加5%
    //               percent.value += 5;
    //           }else {
    //               percent.value+=1
    //           }
    //       }
    //       elapsedTime += 1;
    // }, 1000);
})
function completeLoading(){
    percent.value=100
}
onBeforeUnmount(()=>{
    {
        // 在组件销毁前清除定时器，防止内存泄漏
        clearInterval(intervalId);
    }
})
</script>

<style scoped>

.demo-progress .el-progress--line {
    margin-bottom: 15px;
    width: 350px;
}
</style>
