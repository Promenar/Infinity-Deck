package com.promenar.infinity.domain.tool

enum class ToolRisk {
    SAFE_READ,
    /** 只修改会话内部状态（如任务计划），不触及工作区文件或外部系统。 */
    SESSION_STATE,
    /** 创建会在未来自行执行的任务，所有模式均需用户批准。 */
    SCHEDULE,
    /** 授予智能体新的数据访问权限，所有模式均需用户批准。 */
    ACCESS_GRANT,
    /** 修改智能体或会话配置，所有模式逐次审批，不可限时免审批。 */
    AGENT_CONFIG,
    FILE_WRITE,
    PATCH,
    DELETE,
    PROCESS,
    SCRIPT,
    EXTERNAL_WRITE,
    UNKNOWN,
}
