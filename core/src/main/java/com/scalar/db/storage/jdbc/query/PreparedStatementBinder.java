package com.scalar.db.storage.jdbc.query; // JDBC查询包，包含SQL查询相关的类

import com.scalar.db.api.LikeExpression; // 导入Like表达式API，用于LIKE子句处理
import com.scalar.db.api.TableMetadata; // 导入表元数据API，用于获取列的数据库类型信息
import com.scalar.db.io.BigIntColumn; // 导入BigInt列类型，处理大整数数据
import com.scalar.db.io.BlobColumn; // 导入Blob列类型，处理二进制大对象数据
import com.scalar.db.io.BooleanColumn; // 导入Boolean列类型，处理布尔值数据
import com.scalar.db.io.ColumnVisitor; // 导入列访问者接口，用于遍历不同类型的列
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的数据类型
import com.scalar.db.io.DateColumn; // 导入Date列类型，处理日期数据
import com.scalar.db.io.DoubleColumn; // 导入Double列类型，处理双精度浮点数数据
import com.scalar.db.io.FloatColumn; // 导入Float列类型，处理单精度浮点数数据
import com.scalar.db.io.IntColumn; // 导入Int列类型，处理整数数据
import com.scalar.db.io.TextColumn; // 导入Text列类型，处理文本字符串数据
import com.scalar.db.io.TimeColumn; // 导入Time列类型，处理时间数据
import com.scalar.db.io.TimestampColumn; // 导入Timestamp列类型，处理时间戳数据
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZ列类型，处理带时区的时间戳数据
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入RDB引擎策略接口，用于处理不同数据库的特定行为
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的警告
import java.sql.PreparedStatement; // 导入JDBC预编译语句，用于设置参数并执行SQL
import java.sql.SQLException; // 导入SQL异常类，用于处理数据库操作中的错误
import javax.annotation.concurrent.NotThreadSafe; // 导入并发注解，标记该类不是线程安全的

@NotThreadSafe // 标注该类不是线程安全的，不能在多线程环境下共享使用
public class PreparedStatementBinder implements ColumnVisitor { // PreparedStatement绑定器类，实现ColumnVisitor接口，负责将ScalarDB的Column值绑定到JDBC的PreparedStatement参数中

  private final PreparedStatement preparedStatement; // JDBC预编译语句对象，用于执行SQL并设置参数值
  private final TableMetadata tableMetadata; // 表元数据对象，用于获取列的数据类型信息以便转换为SQL类型
  private final RdbEngineStrategy rdbEngine; // RDB引擎策略对象，用于处理不同数据库的特定行为（如Blob绑定、时间类型转换等）
  private int index = 1; // 参数索引计数器，从1开始递增，用于标识PreparedStatement中的参数位置
  private SQLException sqlException; // SQL异常对象，用于捕获绑定过程中发生的异常，延迟抛出

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接暴露外部可变对象引用
  public PreparedStatementBinder( // 构造函数，初始化PreparedStatement绑定器
      PreparedStatement preparedStatement, // JDBC预编译语句对象，用于绑定参数
      TableMetadata tableMetadata, // 表元数据对象，用于获取列类型信息
      RdbEngineStrategy rdbEngine) { // RDB引擎策略对象，用于处理数据库特定行为
    this.preparedStatement = preparedStatement; // 保存JDBC预编译语句对象引用
    this.tableMetadata = tableMetadata; // 保存表元数据对象引用
    this.rdbEngine = rdbEngine; // 保存RDB引擎策略对象引用
  }

  public void throwSQLExceptionIfOccurred() throws SQLException { // 如果绑定过程中发生了SQL异常，则抛出该异常
    if (sqlException != null) { // 检查是否捕获了SQL异常
      throw sqlException; // 抛出捕获的SQL异常
    }
  }

  @Override
  public void visit(BooleanColumn column) { // 访问Boolean类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setBoolean(index++, column.getBooleanValue()); // 设置Boolean值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(IntColumn column) { // 访问Int类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setInt(index++, column.getIntValue()); // 设置Int值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigInt类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setLong(index++, column.getBigIntValue()); // 设置Long值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(FloatColumn column) { // 访问Float类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setFloat(index++, column.getFloatValue()); // 设置Float值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(DoubleColumn column) { // 访问Double类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setDouble(index++, column.getDoubleValue()); // 设置Double值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(TextColumn column) { // 访问Text类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setString(index++, column.getTextValue()); // 设置String值并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(BlobColumn column) { // 访问Blob类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        rdbEngine.bindBlobColumnToPreparedStatement( // 调用RDB引擎策略的Blob绑定方法，处理不同数据库的Blob绑定差异
            preparedStatement, index++, column.getBlobValueAsBytes()); // 设置Blob字节数组并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(DateColumn column) { // 访问Date类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setObject( // 使用setObject方法设置对象类型的参数
            index++, rdbEngine.getTimeTypeStrategy().convert(rdbEngine.encode(column))); // 通过RDB引擎策略编码并转换日期值，然后递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(TimeColumn column) { // 访问Time类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setObject( // 使用setObject方法设置对象类型的参数
            index++, rdbEngine.getTimeTypeStrategy().convert(rdbEngine.encode(column))); // 通过RDB引擎策略编码并转换时间值，然后递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(TimestampColumn column) { // 访问Timestamp类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setObject( // 使用setObject方法设置对象类型的参数
            index++, rdbEngine.getTimeTypeStrategy().convert(rdbEngine.encode(column))); // 通过RDB引擎策略编码并转换时间戳值，然后递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZ类型列，将其值绑定到PreparedStatement
    try { // 开始捕获SQL异常
      if (column.hasNullValue()) { // 检查列值是否为NULL
        preparedStatement.setNull(index++, getSqlType(column.getName())); // 如果为NULL，则设置NULL值并指定SQL类型
      } else { // 如果不为NULL
        preparedStatement.setObject( // 使用setObject方法设置对象类型的参数
            index++, rdbEngine.getTimeTypeStrategy().convert(rdbEngine.encode(column))); // 通过RDB引擎策略编码并转换带时区的时间戳值，然后递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  public void bindLikeClause(LikeExpression likeExpression) { // 绑定LIKE子句的参数，包括模式字符串和转义字符
    try { // 开始捕获SQL异常
      String pattern = rdbEngine.getPattern(likeExpression); // 通过RDB引擎策略获取LIKE模式字符串，处理不同数据库的LIKE语法差异
      String escape = rdbEngine.getEscape(likeExpression); // 通过RDB引擎策略获取转义字符，处理不同数据库的转义语法差异
      preparedStatement.setString(index++, pattern); // 设置LIKE模式字符串参数并递增索引
      if (escape != null) { // 检查是否存在转义字符
        preparedStatement.setString(index++, escape); // 如果存在转义字符，则设置转义字符参数并递增索引
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常对象，延迟抛出
    }
  }

  private int getSqlType(String name) { // 根据列名获取对应的SQL类型常量（如Types.VARCHAR、Types.INTEGER等）
    DataType dataType = tableMetadata.getColumnDataType(name); // 从表元数据中获取列的ScalarDB数据类型
    return rdbEngine.getSqlTypes(dataType); // 通过RDB引擎策略将ScalarDB数据类型转换为SQL类型常量
  }
}