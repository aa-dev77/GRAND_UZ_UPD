//
// Created by x1y2z on 20.09.2023.
//

#ifndef GRANDUZ_TIMECYCLE_H
#define GRANDUZ_TIMECYCLE_H


#include "ColourSet.h"

class CTimeCycle {

public:
    static inline CColourSet m_CurrentColours;
    static inline RwRGBA m_BelowHorizonGrey;

public:
    static void InjectHooks();
};


#endif //GRANDUZ_TIMECYCLE_H
