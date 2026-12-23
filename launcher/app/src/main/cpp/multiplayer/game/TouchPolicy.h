#pragma once

namespace GrandInput {
struct Bounds {
    float l,t,r,b;
    bool valid() const {
        return l>=0 && t>=0 && r>l+4 && b>t+4 && r<16384 && b<16384;
    }
    bool contains(int x,int y) const { return x>=l && x<=r && y>=t && y<=b; }
};
struct Finger {
    bool down;
    Bounds gas, run;
    bool allowGas, allowRun;
};
// The mobile joystick can request running even without a sprint widget.
// Capture one finger only on the visible pad. Never turn a drag into a press.
struct RunButton {
    float x=0,y=0,r=0;
    int owner=-1;
    bool held=false;
    void clear() { owner=-1; held=false; }
    void hide() { clear(); r=0; }
    void layout(float w,float h) { x=w-h*.115f; y=h*.876f; r=h*.071f; }
    bool event(int type,int id,int px,int py) {
        if(type==4) {clear();return false;}
        if(r<=0 || id<0 || id>2) return false;
        float dx=x-px,dy=y-py;
        bool hit=dx*dx+dy*dy <= r*r;
        if(type==2 && owner==id) clear();
        if(type==2 && hit && owner<0) {owner=id;held=true;return true;}
        if(id!=owner) return false;
        if(type==1) clear();
        else if(!hit) held=false;
        return true;
    }
    unsigned short axis(unsigned short raw) const {
        if(held || r<=0) return raw;
        int v=(short)raw;
        return (unsigned short)(v*38/128);
    }
};
inline RunButton& runButton() { static RunButton button; return button; }
struct Policy {
    Finger fingers[3]{};
    void reset() { for(auto& f:fingers) f={}; }
    void event(int type,int id,int x,int y,Bounds gas={},Bounds run={}) {
        if(type==4) { reset(); return; }
        if(id<0 || id>=3) return;
        Finger& f=fingers[id];
        if(type==1) f={};
        if(type==2) f={true,gas,run,!gas.valid() || gas.contains(x,y),!run.valid() || run.contains(x,y)};
        if(type==3 && f.down) {
            if(f.gas.valid() && !f.gas.contains(x,y)) f.allowGas=false;
            if(f.run.valid() && !f.run.contains(x,y)) f.allowRun=false;
        }
    }
    bool allowed(bool gas) const {
        bool active=false;
        for(const auto& f:fingers) if(f.down) {
            active=true;
            if(gas ? f.allowGas : f.allowRun) return true;
        }
        return !active;
    }
};
inline Policy& policy() { static Policy p; return p; }
inline unsigned streamingMB(unsigned total,unsigned available,bool arm32) {
    unsigned mb=!total ? 256 : total<2900 ? 160 : total<4600 ? 208 : total<6600 ? 256 : total<9500 ? 320 : 384;
    if(arm32 && mb>256) mb=256;
    if(available && mb>available/4) mb=available<640 ? 160 : available/4;
    return mb;
}
}
