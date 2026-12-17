import {defineStore} from "pinia";
import {ref} from "vue";

export const useVideoStore=defineStore('video',()=>{
    const video=ref([])

    function setInfo(newInfo){
        video.value=newInfo
    }

    function removeInfo(){
        video.value={}
    }

    return {video,setInfo,removeInfo}
},{
    persist:true
})