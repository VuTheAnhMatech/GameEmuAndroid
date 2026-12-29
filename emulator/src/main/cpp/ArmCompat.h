// VBA-M assumes that every non-Apple GCC-compatible compiler supports
// __attribute__((regparm(1))). It is x86-only, so omit it on ARM.
#define regparm(count)
