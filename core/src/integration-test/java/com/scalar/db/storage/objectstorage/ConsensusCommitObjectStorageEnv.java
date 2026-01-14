package com.scalar.db.storage.objectstorage; // 包声明，定义该类位于scalardb框架的objectstorage存储模块下

import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils; // 导入共识提交事务测试工具类，用于提供测试相关的属性配置和工具方法
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Properties; // 导入Properties类，用于管理配置属性

public class ConsensusCommitObjectStorageEnv { // 共识提交对象存储环境配置类，为基于对象存储的共识提交事务提供测试环境配置，继承自ObjectStorageEnv并添加共识提交相关配置
  private ConsensusCommitObjectStorageEnv() {} // 私有构造方法，防止实例化，该类作为工具类仅提供静态方法

  public static Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称生成包含对象存储和共识提交配置的Properties对象
    Properties properties = ObjectStorageEnv.getProperties(testName); // 调用父类ObjectStorageEnv的getProperties方法，获取基础的对象存储配置属性

    // Add testName as a coordinator schema suffix // 将测试名称作为协调器命名空间的后缀添加，确保不同测试使用独立的协调器命名空间
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用共识提交测试工具方法，将测试名称添加到协调器命名空间后缀中，实现测试隔离

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载并返回完整的共识提交配置属性，包括协调器配置和事务相关参数
  } // 方法结束

  public static Map<String, String> getCreationOptions() { // 获取对象存储创建选项的静态方法，返回创建对象存储时所需的配置选项
    return ObjectStorageEnv.getCreationOptions(); // 委托给父类ObjectStorageEnv的getCreationOptions方法，返回对象存储的创建配置选项
  } // 方法结束
} // 类定义结束