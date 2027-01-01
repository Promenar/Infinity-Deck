// 独立进程对定长样本做整数汇总。只允许实验宿主的固定入口。
#include <stdio.h>
int main(void) {
    unsigned long long total = 0;
    for (unsigned i = 1; i <= 65536; ++i) total += i;
    printf("%llu\n", total);
    return 0;
}
