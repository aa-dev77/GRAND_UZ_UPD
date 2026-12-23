//
// Created by GrandConfig on 20.10.2025.
//
#pragma once

#include <string>
// by GrandConfig (Egor Kuzn )
struct GrandConfig
{
    std::string szHost = "141.145.156.162";
    int iPort = 7777;
};

inline GrandConfig GetGrandConfig()
{
    GrandConfig config;
    return config;
}