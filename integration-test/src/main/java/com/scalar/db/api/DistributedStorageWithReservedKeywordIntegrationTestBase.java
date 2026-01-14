package com.scalar.db.api;

public abstract class DistributedStorageWithReservedKeywordIntegrationTestBase // 这是一个抽象测试基类，专门用于测试分布式存储在使用保留关键字作为表名或列名时的行为，继承自通用的分布式存储集成测试基类
    extends DistributedStorageIntegrationTestBase { // 继承自DistributedStorageIntegrationTestBase，复用其通用的测试基础设施和测试方法

  private static final String TEST_NAME = "storage_reserved_kw"; // 定义测试名称常量，用于标识这是一组关于保留关键字的测试，该名称会被getTestName()方法返回

  @Override // 重写父类方法，提供当前测试类的特定测试名称
  protected String getTestName() { // 返回当前测试的名称标识，用于在测试执行过程中区分不同的测试套件
    return TEST_NAME; // 返回预定义的测试名称常量"storage_reserved_kw"
  }
}
