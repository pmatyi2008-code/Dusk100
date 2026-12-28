import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

public final class HandLamp {
    static int intensity(Item item) {
        if(item==Items.TORCH) return 14;
        if(item==Items.SOUL_TORCH) return 10;
        if(item==Items.REDSTONE_TORCH) return 7;
        return 0;
    }
    static Vec3 offset(Vec3 eye, Vec3 view, boolean rightMain, int main, int off) {
        double side=(main==off?0:(main>off?1:-1))*(rightMain?0.34:-0.34);
        Vec3 right=new Vec3(-view.z,0,view.x).normalize();
        return eye.add(right.scale(side)).add(view.scale(0.31)).add(0,-0.39,0);
    }
    static FogData encode(FogData data,Vec3 pos,int level,boolean submerged) {
        // Encode camera-relative coordinates beyond the view frustum. Keep fog
        // colour and all six distances usable by ordinary vanilla shaders.
        data.environmentalStart=1048576f+(float)pos.x*256f;
        data.environmentalEnd=2097152f+(float)pos.y*256f;
        data.renderDistanceStart=Float.MAX_VALUE;
        data.renderDistanceEnd=Float.MAX_VALUE;
        data.skyEnd=67108864f+(float)pos.z*32768f;
        data.cloudEnd=33554432f+(level+(submerged?32:0))*1024f;
        return data;
    }
    public static FogData frame(FogData data,Camera camera,float partial,FogType fluid) {
        boolean wet=fluid==FogType.WATER;
        if(camera.entity() instanceof Player p && !p.isSpectator()){
            int main=intensity(p.getMainHandItem().getItem());
            int off=intensity(p.getOffhandItem().getItem());
            if(main+off>0){
                Vec3 eye=p.getEyePosition(partial).subtract(camera.position());
                if(eye.lengthSqr()<4096) return encode(data,offset(eye,p.getViewVector(partial),
                    p.getMainArm()==HumanoidArm.RIGHT,main,off),Math.max(main,off),wet);
            }
        }
        return encode(data,Vec3.ZERO,0,wet);
    }
}
