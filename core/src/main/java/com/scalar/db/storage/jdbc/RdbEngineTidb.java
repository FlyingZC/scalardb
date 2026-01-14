package com.scalar.db.storage.jdbc;

import com.scalar.db.common.CoreError;
import com.scalar.db.io.DataType;

/**
 * This implements a RdbEngine for TiDB that extends MySQL one. TiDB is MySQL compatible and uses
 * the same connection string, so special handling is needed to instantiate it, cf. {@link
 * RdbEngineFactory#create(JdbcConfig)}
 */ // TiDB关系数据库引擎实现类，继承自MySQL引擎，用于处理TiDB特有的数据库行为
public class RdbEngineTidb extends RdbEngineMysql { // 构造函数，接收Jdbc配置对象并传递给父类MySQL引擎初始化

  RdbEngineTidb(JdbcConfig config) { // 调用父类RdbEngineMysql的构造函数，使用相同的配置初始化TiDB引擎
    super(config);
  }

  @Override // 重写父类方法，在修改列类型时检查TiDB不支持的数据类型转换
  public void throwIfAlterColumnTypeNotSupported(DataType from, DataType to) { // 检查是否尝试将BLOB类型转换为TEXT类型，这是TiDB不支持的操作
    if (from == DataType.BLOB && to == DataType.TEXT) { // 抛出不支持操作异常，包含TiDB特定的错误信息和类型转换详情
      throw new UnsupportedOperationException(
          CoreError.JDBC_TIDB_UNSUPPORTED_COLUMN_TYPE_CONVERSION.buildMessage(
              from.toString(), to.toString()));
    }
  }
}
