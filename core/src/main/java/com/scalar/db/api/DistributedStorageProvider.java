package com.scalar.db.api; // 定义包名，位于com.scalar.db.api包下

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于配置分布式存储的参数

/**
 * A class that creates {@link DistributedStorage} and {@link DistributedStorageAdmin} instances. // 创建DistributedStorage和DistributedStorageAdmin实例的类
 * Each storage adapter should implement this class to instantiate its implementations of {// 每个存储适配器都应该实现这个类来实例化其DistributedStorage和DistributedStorageAdmin实现
 * DistributedStorage} and {@link DistributedStorageAdmin}. The implementations are assumed to be // 这些实现假设通过java.util.ServiceLoader加载
 * loaded by {@link java.util.ServiceLoader}.
 */
public interface DistributedStorageProvider { // 分布式存储提供者接口，用于创建分布式存储和管理员实例

  /**
   * Returns the name of the adapter. This is for the configuration {@link DatabaseConfig#STORAGE}. // 返回适配器的名称，用于配置DatabaseConfig#STORAGE参数
   *
   * @return the name of the adapter // 返回适配器名称字符串
   */
  String getName(); // 获取适配器名称的方法，返回存储适配器的标识符

  /**
   * Creates an instance of {@link DistributedStorage} for the adapter. // 为适配器创建DistributedStorage实例
   *
   * @param config a database config // 数据库配置对象，包含存储连接等配置信息
   * @return an instance of {@link DistributedStorage} for the adapter // 返回适配器的DistributedStorage实例
   */
  DistributedStorage createDistributedStorage(DatabaseConfig config); // 根据配置创建分布式存储实例的方法

  /**
   * Creates an instance of {@link DistributedStorageAdmin} for the adapter. // 为适配器创建DistributedStorageAdmin实例
   *
   * @param config a database config // 数据库配置对象，包含存储连接等配置信息
   * @return an instance of {@link DistributedStorageAdmin} for the adapter // 返回适配器的DistributedStorageAdmin实例
   */
  DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config); // 根据配置创建分布式存储管理员实例的方法
} // 接口结束