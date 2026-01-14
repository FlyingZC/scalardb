package com.scalar.db.util.groupcommit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GroupCommitConfigTest { // 测试类，用于验证 GroupCommitConfig 配置类的各个属性获取方法是否正确返回配置值
  @Test
  void slotCapacity_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证 slotCapacity() 方法是否能正确返回配置的槽位容量值
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，设置槽位容量为 10

    // Act / Assert
    assertThat(config.slotCapacity()).isEqualTo(10); // 断言：验证 slotCapacity() 方法返回的值是否为 10
  }

  @Test
  void groupCloseTimeoutMillis_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证 groupSizeFixTimeoutMillis() 方法是否能正确返回配置的组大小固定超时时间
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，设置组大小固定超时时间为 20 毫秒

    // Act / Assert
    assertThat(config.groupSizeFixTimeoutMillis()).isEqualTo(20); // 断言：验证 groupSizeFixTimeoutMillis() 方法返回的值是否为 20
  }

  @Test
  void delayedSlotMoveTimeoutMillis_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证 delayedSlotMoveTimeoutMillis() 方法是否能正确返回配置的延迟槽位移动超时时间
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，设置延迟槽位移动超时时间为 30 毫秒

    // Act / Assert
    assertThat(config.delayedSlotMoveTimeoutMillis()).isEqualTo(30); // 断言：验证 delayedSlotMoveTimeoutMillis() 方法返回的值是否为 30
  }

  @Test
  void oldGroupAbortTimeoutMillis_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证 oldGroupAbortTimeoutMillis() 方法是否能正确返回配置的旧组终止超时时间
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，设置旧组终止超时时间为 40 毫秒

    // Act / Assert
    assertThat(config.oldGroupAbortTimeoutMillis()).isEqualTo(40); // 断言：验证 oldGroupAbortTimeoutMillis() 方法返回的值是否为 40
  }

  @Test
  void timeoutCheckIntervalMillis_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证 timeoutCheckIntervalMillis() 方法是否能正确返回配置的超时检查间隔时间
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，设置超时检查间隔时间为 50 毫秒

    // Act / Assert
    assertThat(config.timeoutCheckIntervalMillis()).isEqualTo(50); // 断言：验证 timeoutCheckIntervalMillis() 方法返回的值是否为 50
  }

  @Test
  void metricsMonitorLogEnabled_GivenNoParameter_ShouldReturnFalseAsDefaultValue() { // 测试方法：验证 metricsMonitorLogEnabled() 方法在不指定参数时是否返回默认值 false
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50); // 准备测试数据：创建 GroupCommitConfig 实例，不指定 metricsMonitorLogEnabled 参数

    // Act / Assert
    assertThat(config.metricsMonitorLogEnabled()).isFalse(); // 断言：验证 metricsMonitorLogEnabled() 方法返回的值是否为 false（默认值）
  }

  @Test
  void metricsMonitorLogEnabled_GivenTrue_ShouldReturnTrue() { // 测试方法：验证 metricsMonitorLogEnabled() 方法在指定 true 参数时是否返回 true
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50, true); // 准备测试数据：创建 GroupCommitConfig 实例，指定 metricsMonitorLogEnabled 为 true

    // Act / Assert
    assertThat(config.metricsMonitorLogEnabled()).isTrue(); // 断言：验证 metricsMonitorLogEnabled() 方法返回的值是否为 true
  }

  @Test
  void metricsMonitorLogEnabled_GivenFalse_ShouldReturnFalse() { // 测试方法：验证 metricsMonitorLogEnabled() 方法在指定 false 参数时是否返回 false
    // Arrange
    GroupCommitConfig config = new GroupCommitConfig(10, 20, 30, 40, 50, false); // 准备测试数据：创建 GroupCommitConfig 实例，指定 metricsMonitorLogEnabled 为 false

    // Act / Assert
    assertThat(config.metricsMonitorLogEnabled()).isFalse(); // 断言：验证 metricsMonitorLogEnabled() 方法返回的值是否为 false
  }
}
