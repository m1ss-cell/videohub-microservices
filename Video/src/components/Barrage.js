class Barrage{
    constructor(canvas,canvasWidth,canvasHeight,highwayAmount,fontSize) {
        this.canvas=document.getElementById(canvas)
        this.context=this.canvas.getContext("2d")
        this.canvasHeight=canvasHeight
        this.canvasWidth=canvasWidth

        this.canvas.width=this.canvasWidth
        this.canvas.height=this.canvasHeight

        this.barrageList=[]
        this.textList=[]
        this.fontSize=fontSize
        this.context.fontSize=`${this.fontSize}px STheiti,SimHei`
        this.highwayAmount=[]
        this.initTop(highwayAmount)
        this.draw=false
        this.clickStop=true
    }
    initTop(highwayAmount){
        const maxHighwayAmount=parseInt(this.canvasHeight/(this.fontSize+20))
        maxHighwayAmount<highwayAmount?highwayAmount=maxHighwayAmount:""
        for (let i=1;i<highwayAmount;i++){
            this.highwayAmount.push(((this.fontSize+20)*i))
        }
    }

    initTest(text,color){
        let value=text
        let barrageTest={
            value,
            top:this.highwayAmount.splice(0,1)[0],
            left:this.canvasWidth,
            color:color,
            offset:Math.ceil(Math.random()*3),
            width:Math.ceil(this.context.measureText(value).width),
            occupation:true
        }
        return barrageTest
    }

    addTest(text,color){
        if(this.draw){
            if(this.highwayAmount.length!==0){
                this.barrageList.push(this.initTest(text,color))
            }
            else {
                this.textList.push(this.initTest(text,color))
            }
        }else {
            this.textList.push(this.initTest(text,color))
            this.draw=true
            this.runBarrage()
        }
    }

    runBarrage(){
        this.textList.splice(0,this.highwayAmount.length).forEach((val)=>{
            this.barrageList.push(val)
        })
        this.drawBarrage()
    }

    drawBarrage(){
        this.context.clearRect(0,0,this.canvasWidth,this.canvasHeight)
        for (let i=0;i<this.barrageList.length;i++){
            this.barrageList[i].left+this.barrageList[i].width<=0?this.barrageList.splice(i,1):""
        }
        this.barrageList.forEach((val)=>{
            this.context.fillStyle=val.color

            this.context.fillText(`${val.value}`,val.left,val.top)
            val.occupation && val.left+val.width<=this.canvasWidth?this.consumeTest(val):""
            val.left-=1

        })
        this.barrageList.length===0?this.draw=false:requestAnimationFrame(this.drawBarrage.bind(this))
    }
    // 在 drawBarrage 方法中，修复移除逻辑
    // drawBarrage() {
    //     this.context.clearRect(0, 0, this.canvasWidth, this.canvasHeight);
    //
    //     for (let i = this.barrageList.length - 1; i >= 0; i--) {
    //         if (this.barrageList[i].left + this.barrageList[i].width <= 0) {
    //             this.barrageList.splice(i, 1);
    //         }
    //     }
    //
    //     this.barrageList.forEach((val) => {
    //         this.context.fillStyle = val.color;
    //         this.context.fillText(`${val.value}`, val.left, val.top);
    //
    //         if (val.occupation && val.left + val.width <= this.canvasWidth) {
    //             this.consumeTest(val);
    //         }
    //
    //         val.left -= 1;
    //     });
    //
    //     if (this.barrageList.length === 0) {
    //         this.draw = false;
    //     } else {
    //         requestAnimationFrame(this.drawBarrage.bind(this));
    //     }
    // }



    consumeTest(val){
        val.occupation=false
        setTimeout(()=>{
            if(this.textList.length!==0){
                this.barrageList.push(this.textList.splice(0,1)[0])
            }
        },500)
    }

}

export default {
    Barrage
}