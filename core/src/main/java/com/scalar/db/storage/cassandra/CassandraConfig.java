package com.scalar.db.storage.cassandra;

import com.scalar.db.config.DatabaseConfig;

public class CassandraConfig { // Cassandra存储配置类，负责封装Cassandra数据库的配置信息和验证逻辑，确保配置的正确性并提供元数据keyspace的访问
  public static final String STORAGE_NAME = "cassandra"; // 存储类型名称常量，标识当前使用的是Cassandra存储后端
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 配置前缀常量，用于构建Cassandra特定的配置项前缀，格式为"scalar.db.cassandra."
  private final String metadataKeyspace; // 元数据keyspace名称，用于存储ScalarDB的系统元数据表，如transaction表和metadata表，在对象初始化后不可变

  public CassandraConfig(DatabaseConfig databaseConfig) { // 构造函数，接收DatabaseConfig对象并验证存储类型，同时初始化元数据keyspace
    String storage = databaseConfig.getStorage(); // 从数据库配置中获取存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为cassandra，如果不是则抛出异常
      throw new IllegalArgumentException( // 抛出非法参数异常，提示用户storage配置必须是cassandra
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'"); // 错误消息，明确指出正确的存储类型值
    }
    metadataKeyspace = databaseConfig.getSystemNamespaceName(); // 从配置中获取系统命名空间名称，用于存储ScalarDB的元数据表
  }

  public String getMetadataKeyspace() { // 获取元数据keyspace名称的方法，返回用于存储系统元数据的Cassandra keyspace名称
    return metadataKeyspace; // 返回元数据keyspace名称
  }
}
