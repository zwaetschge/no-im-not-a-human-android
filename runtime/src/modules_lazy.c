/*
 * modules_lazy.c - Clean-room module layout table for Lazy JIT builds (ZERO generated game code).
 *
 * Only specifies the filenames and fixed non-overlapping load addresses of the user's own
 * PC installation. Imports and function code are parsed and JIT-compiled directly from the
 * user's PE files on-device at runtime.
 */
#ifdef W64_LAZY_JIT
#include "w64_gen.h"

static const uint32_t k_zero_disp = 0;

const w64_modspec_t w64_modspecs[] = {
    { "NoImNotAHuman",       "NoImNotAHuman.exe",                                         0x140000000ull, NULL, &k_zero_disp, NULL, 0 },
    { "UnityPlayer",         "UnityPlayer.dll",                                           0x180000000ull, NULL, &k_zero_disp, NULL, 0 },
    { "GameAssembly",        "GameAssembly.dll",                                          0x182400000ull, NULL, &k_zero_disp, NULL, 0 },
    { "baselib",             "baselib.dll",                                               0x187500000ull, NULL, &k_zero_disp, NULL, 0 },
    { "lib_burst_generated", "NoImNotAHuman_Data/Plugins/x86_64/lib_burst_generated.dll", 0x187600000ull, NULL, &k_zero_disp, NULL, 0 },
};

const int w64_nmodspecs = (int)(sizeof(w64_modspecs) / sizeof(w64_modspecs[0]));
#endif /* W64_LAZY_JIT */
