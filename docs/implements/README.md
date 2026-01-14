1.帮我分析当前 scalardb 分布式事务框架的实现原理，输出 markdown 博客文档，要求如下：
1.先编写一个大纲文档，包含 scalardb 的所有功能特性，模板如下：
```
# 大纲
## 知识点

## 架构

## 学习计划

## 模块

## 功能点
```

2.然后按照功能点依次编写对应的源码分析 markdown 博客，有多少个功能点就输出多少篇博客，要求尽可能详细，能彻底理解 scalardb 分布式事务实现原理，参考模板如下：
```
# Narayana启动-注册恢复模块流程

## 使用代码
```java
// narayana 在启动阶段使用如下 api 加载恢复模块
XARecoveryModulexaRecoveryModule = XARecoveryModule.getRegisteredXARecoveryModule();
```

## 总体流程
```km
注册恢复模块
    反射创建 RecoveryEnvironmentBean 配置信息实例
    加载 RecoveryActivators
    启动 RecoveryActivators
    初始化 PeriodicRecovery
        设置恢复状态 INACTIVE
        设置恢复mode ENABLED
    加载恢复模块，module包括:
    1.com.arjuna.ats.internal.arjuna.recovery.AtomicActionRecoveryModule
    2.com.arjuna.ats.internal.jta.recovery.arjunacore.XARecoveryModule
    反射实例化并初始化 上面的 AtomicActionRecoveryModule 和 XARecoveryModule
        1.反射实例化 AtomicActionRecoveryModule
            AtomicActionRecoveryModule 构造方法里初始化 storeManager
            获取存储类型，此处是文件存储 ShadowNoFileLockStore
            实例化存储，此处是 ShadowNoFileLockStore->父类ShadowingStore->父类FileSystemStore->父类 ObjectStore
            从文件路径中恢复事务存储信息
        2.反射实例化 XARecoveryModule
```

### 调用链路

## 相关类详细解释
中文代码注释的，包含涉及到的重要类和方法。
```
