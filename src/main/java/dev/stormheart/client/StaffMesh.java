package dev.stormheart.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Original model in sixteenths of a block. Rigid parts are tessellated once per palette. */
final class StaffMesh {
    static final double TAU = Math.PI * 2;
    static final double HEART = 17.8;
    static final int[] BRASS = {0x67302A,0xA95921,0xC88126,0xF7B74F,0xFFEEAB,0xBC6722,0x933624,0x713534};
    static final int[] EDGE = {0x9F4B20,0xE4983F,0xFFF4A4,0xF6CF6A,0xFFF4B5,0xEDA942,0xC6742A,0x94502F};
    static final int[] NIGHT = {0x0A0C20,0x1B1B39,0x323455,0x4F5677,0x2C355A,0x192643,0x0D1227,0x08091D};
    static final int[] INK = {0x07091A,0x161828,0x252544,0x302C50,0x1D1B38,0x13132F,0x0D0921,0x0C0819};
    static final int[] WRAP = {0x1F1231,0x442A54,0x603F65,0x735274,0x532B5B,0x361F52,0x1E1030,0x130B24};
    static final int[][] PALETTES = {
        {0x102F9D,0x1468EF,0x0CC7FF,0x58FCFF,0xBFFFFF,0x1ACDFF,0x0079F8,0x1232A0},
        {0xA82B28,0xEE5313,0xFF9A0B,0xFFE34C,0xFFFFAC,0xFFC129,0xFF5B15,0xB6362A},
        {0x4721AA,0x6E27E6,0xAF45FF,0xDF92FF,0xFFCEFF,0xD549FF,0x7A2EFF,0x3316A4}
    };
    private float[] xyz = new float[3072];
    private int[] colors = new int[1024];
    private int size;
    private void vertex(Vec3 p, int rgb) {
        if (size == colors.length) {
            colors = Arrays.copyOf(colors, size*2);
            xyz = Arrays.copyOf(xyz, size*6);
        }
        xyz[size*3] = (float)p.x;
        xyz[size*3+1] = (float)p.y;
        xyz[size*3+2] = (float)p.z;
        colors[size++] = rgb | 0xff000000;
    }
    private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        vertex(a,color); vertex(b,color); vertex(c,color); vertex(d,color);
    }
    void draw(VertexConsumer out, Matrix4f m) {
        for (int i=0;i<size;i++)
            out.addVertex(m,xyz[3*i],xyz[3*i+1],xyz[3*i+2]).setColor(colors[i]);
    }
    private static int mix(int a,int b,double k) {
        return (int)(((a>>16)&255)*(1-k)+((b>>16)&255)*k)<<16
                | (int)(((a>>8)&255)*(1-k)+((b>>8)&255)*k)<<8
                | (int)((a&255)*(1-k)+(b&255)*k);
    }
    private static Vec3 section(Vec3 base, Vec3 side, Vec3 up, double x, double z, int k) {
        double a = (k-3.5)*Math.PI/4;
        return base.add(side.scale(x*Math.sin(a))).add(up.scale(z*Math.cos(a)));
    }
    private void tube(Vec3 a,Vec3 b,double r1,double r2,int[] mat) {
        Vec3 axle=b.subtract(a).normalize();
        Vec3 u=axle.cross(Math.abs(axle.z)>.93 ? new Vec3(0,1,0) : new Vec3(0,0,1)).normalize();
        Vec3 v=u.cross(axle);
        for (int i=0; i<8;i++) {
            Vec3 a1=section(a,u,v,r1,r1,i), a2=section(a,u,v,r1,r1,i+1);
            Vec3 b1=section(b,u,v,r2,r2,i), b2=section(b,u,v,r2,r2,i+1);
            face(a1,a2,b2,b1,mat[i]);
        }
    }
    private void turn(int[] mat, double... profile) {
        for(int i=0;i<profile.length-2;i+=2)
            tube(new Vec3(0,profile[i],0),new Vec3(0,profile[i+2],0),profile[i+1],profile[i+3],mat);
    }
    private void band(double y,double w,double radius,int[] mat) {
        turn(mat, y-w*.5, radius*.70, y-w*.32,radius, y+w*.32,radius, y+w*.5,radius*.70);
    }
    // A swept blade, with a raised polished ridge and recessed bevels on both sides.
    private void blade(int mirror,int[] mat,double... points) {
        Vec3[] prev=new Vec3[8];
        for(int k=0;k<points.length;k+=4) {
            int before=Math.max(0,k-4), after=Math.min(points.length-4,k+4);
            Vec3 pos=new Vec3(points[k]*mirror,points[k+1],0);
            Vec3 right=new Vec3((points[after+1]-points[before+1])*mirror,points[before]-points[after],0).normalize();
            Vec3[] next=new Vec3[8];
            for(int i=0;i<8;i++)
                next[i]=section(pos,right,new Vec3(0,0,1),points[k+2],points[k+3],i);
            if (k>0) for(int i=0;i<8;i++)
                face(prev[i],prev[(i+1)%8],next[(i+1)%8],next[i],mat[i]);
            prev=next;
        }
    }
    private void inlay(int side,double z,int[] mat,double width,double... xy) {
        for (int i=0;i<xy.length-2;i+=2) {
            Vec3 a=new Vec3(side*xy[i],xy[i+1],z);
            Vec3 b=new Vec3(side*xy[i+2],xy[i+3],z);
            tube(a,b,width,width,mat);
        }
    }
    static StaffMesh body(int[] gem) {
        StaffMesh m=new StaffMesh();
        // Counterweight, telescoping octagonal shaft and central grip.
        m.turn(NIGHT,-13.9,0, -11.8,.91, -10.5,.69, -4.2,.48, 4.35,.48, 9.6,.72, 11.8,1.12, 13.6,0);
        m.turn(gem,-14.7,0, -12.6,.70, -11.7,.46);
        m.turn(BRASS,-13.3,.39,-11.85,.94,-11.38,.71);
        m.band(-11.76,.32,.97,EDGE);
        m.band(-11.25,.30,.82,gem);
        m.band(-10.9,.36,.85,BRASS);
        m.turn(INK,-4.6,.58, -4.18,.76,4.18,.76,4.6,.58);
        for (int i=0;i<10;i++) {
            double y=-4.12+i*.83;
            m.turn(WRAP,y,.71,y+.17,.82,y+.63,.795,y+.76,.71);
        }
        for (int side : new int[]{-1,1}) {
            m.band(side*3.29,.14,.84,BRASS);
            m.band(side*4.35,.61,.94,BRASS);
            m.band(side*4.64,.17,.94,EDGE);
            m.band(side*4.92,.34,.73,gem);
            m.band(side*5.20,.22,.76,BRASS);
        }
        m.band(9.05,.45,.89,BRASS);
        m.band(9.42,.26,.95,gem);
        m.band(9.8,.4,1.06,EDGE);
        for(int side:new int[]{-1,1}) {
            for(int z:new int[]{-1,1}) {
                m.inlay(side,z*.54,BRASS,.095,.25,5.22,.39,7.9,.57,9.1);
                m.inlay(side,z*.56,gem,.083,.17,-5.26,.20,-9.0,.37,-10.89);
            }
            // Two short inverted spurs taper down the pole.
            m.blade(side,BRASS, .47,10.5,.36,.49, 1.40,9.7,.31,.41,1.60,8.4,.19,.22,1.34,7.63,0,0);
            // Wing-shaped lower guards, dark interior and gold edge.
            m.blade(side,BRASS, .26,10.45,.58,.61, 2.4,11.82,.73,.65,4.4,12.15,.5,.44,6.1,13.3,0,0);
            m.blade(side,NIGHT, .46,10.6,.33,.83, 2.4,11.84,.48,.74,4.35,12.22,.28,.48,5.85,13.14,0,0);
            // Crown. Gold outer tips curl inwards around the suspended crystal.
            m.blade(side,BRASS, .3,11.52,.92,.92,2.68,13.04,.92,.86,4.47,15.64,.72,.72,
                    4.83,17.72,.54,.52,4.20,20.09,.36,.32,3.14,21.75,0,0);
            m.blade(side,NIGHT, .31,11.66,.71,1.12,2.72,13.15,.70,1.02,4.40,15.65,.49,.90,
                    4.86,17.73,.34,.72,4.23,20.10,.19,.39,3.64,20.99,0,0);
            m.blade(side,EDGE, 3.5,14.36,.26,.52,5.18,15.39,.46,.45,6.3,17.28,.26,.38,6.55,18.95,0,0);
            m.blade(side,gem, 4.67,15.45,.08,.31,5.57,16.71,.25,.34,5.94,18.49,0,0);
            m.blade(side,EDGE,.27,11.73,.51,.90,1.76,13.29,.43,.86,2.5,15.04,.19,.37,2.44,16.01,0,0);
            for(int z:new int[]{-1,1}) {
                m.inlay(side,z*.87,gem,.113,1.97,12.65,2.76,13.19,4.37,15.66);
                m.inlay(side,z*.68,gem,.092,4.37,15.65,4.83,17.78,4.50,19.04);
                m.inlay(side,z*.64,EDGE,.086,1.58,11.35,2.72,11.91,4.28,12.21);
            }
        }
        m.turn(BRASS,10,.78,10.8,1.59,11.7,1.73,12.25,1.03,13.22,.55,13.73,0);
        m.band(10.48,.27,1.34,EDGE);
        for(int z:new int[]{-1,1}){
            Vec3 a=new Vec3(0,11.56,1.5*z);
            m.tube(a,a.add(0,0,.24*z),1.03,.87,EDGE);
            m.tube(a.add(0,0,.22*z),a.add(0,0,.64*z),.84,0,gem);
        }
        return m;
    }

    // Each face has separate hues and a triangular facet cut into the main prism.
    static StaffMesh jewel(int[] g) {
        StaffMesh m=new StaffMesh();
        Vec3 bottom=new Vec3(0,-3.55,0), top=new Vec3(0,3.56,0);
        for (int i=0;i<6;i++) {
            double a=i*TAU/6, b=(i+1)*TAU/6;
            Vec3 lower=new Vec3(1.43*Math.sin(a),-.60,1.43*Math.cos(a));
            Vec3 lowerB=new Vec3(1.43*Math.sin(b),-.60,1.43*Math.cos(b));
            Vec3 upper=new Vec3(1.53*Math.sin(a),1.04,1.53*Math.cos(a));
            Vec3 upperB=new Vec3(1.53*Math.sin(b),1.04,1.53*Math.cos(b));
            int color=g[new int[]{2,1,5,2,4,5}[i]];
            m.vertex(bottom,g[0]); m.vertex(lower,mix(color,g[1],.35));
            m.vertex(lowerB,mix(color,g[2],.25)); m.vertex(bottom,g[0]);
            m.face(lower,upper,lowerB,lower,mix(color,g[3],.22));
            m.face(upper,upperB,lowerB,upper,mix(color,g[1],.34));
            m.vertex(upper,mix(color,g[3],.23)); m.vertex(top,0xFFFFFF);
            m.vertex(upperB,mix(color,0xffffff,i%2==0?.58:.2)); m.vertex(upper,mix(color,g[3],.23));
            m.tube(bottom,lower,.013,.048,g);
            m.tube(lower,upper,.048,.038,g);
            m.tube(upper,top,.04,.006,EDGE);
        }
        return m;
    }
}
