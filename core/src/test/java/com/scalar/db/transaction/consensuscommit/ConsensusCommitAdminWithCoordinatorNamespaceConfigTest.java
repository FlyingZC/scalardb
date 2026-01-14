package com.scalar.db.transaction.consensuscommit;

import java.util.Optional;

public class ConsensusCommitAdminWithCoordinatorNamespaceConfigTest extends ConsensusCommitAdminTestBase { // 测试类，用于测试带有协调器命名空间配置的ConsensusCommit Admin，继承自ConsensusCommitAdminTestBase基类

  @Override // 重写父类方法，提供特定的协调器命名空间配置
  protected Optional<String> getCoordinatorNamespaceConfig() { // 重写方法，返回协调器命名空间配置，用于测试场景中指定事务协调器使用的命名空间
    return Optional.of("my_coordinator_ns"); // 返回包含协调器命名空间"my_coordinator_ns"的Optional对象，指定事务协调器使用该命名空间来存储元数据
  } // 方法结束
} // 类结束
