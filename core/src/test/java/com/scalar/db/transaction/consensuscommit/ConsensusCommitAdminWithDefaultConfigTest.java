package com.scalar.db.transaction.consensuscommit;

import java.util.Optional;

public class ConsensusCommitAdminWithDefaultConfigTest extends ConsensusCommitAdminTestBase { // 使用默认配置的ConsensusCommit管理器测试类，继承自ConsensusCommitAdminTestBase基类，用于测试在没有指定协调器命名空间配置情况下的管理器行为

  @Override
  protected Optional<String> getCoordinatorNamespaceConfig() { // 重写基类方法，获取协调器命名空间配置，返回Optional.empty()表示使用默认配置（即不指定协调器命名空间，将使用默认的命名空间）
    return Optional.empty(); // 返回空的Optional对象，表示没有配置协调器命名空间，将使用ConsensusCommit的默认行为
  }
}
