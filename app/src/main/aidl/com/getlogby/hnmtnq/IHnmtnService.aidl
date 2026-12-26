package com.getlogby.hnmtnq;

/**
 * 运行在 Shizuku 提供的 shell 上下文（uid 2000 / u:r:shell:s0）里的服务。
 *
 * 所有内核操作都由 shell 里启动的 timer_honor_x70 完成；本接口只负责
 * 执行命令、搬运文件，不直接读写内核。
 */
interface IHnmtnService {

    /** 执行命令，stdout+stderr 合并；返回 "exitCode\n<输出>"（上限 512 KiB）。 */
    String exec(String command);

    /** 分块推文件（binder 单次事务约 1 MiB，客户端按 256 KiB 切）。 */
    void fileOpen(String path);

    void fileWrite(in byte[] chunk);

    /** mode 是八进制数值，例如 0755 = 493。 */
    void fileClose(int mode);

    void destroy();
}
