package com.scalar.db.storage.jdbc; // 包声明,定义该类所在的包路径,属于JDBC存储模块

import com.scalar.db.api.Result; // 导入Result接口,用于表示数据库查询结果
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类,用于表示表的元数据信息(列名、列类型、分区键等)
import com.scalar.db.common.ResultImpl; // 导入ResultImpl类,Result接口的不可变实现类,用于封装查询结果
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类,用于表示长整型列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类,用于表示二进制大对象列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类,用于表示布尔型列
import com.scalar.db.io.Column; // 导入Column基类,表示数据库列的通用抽象
import com.scalar.db.io.DataType; // 导入DataType枚举,定义ScalarDB支持的所有数据类型
import com.scalar.db.io.DateColumn; // 导入DateColumn类,用于表示日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类,用于表示双精度浮点列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类,用于表示单精度浮点列
import com.scalar.db.io.IntColumn; // 导入IntColumn类,用于表示整型列
import com.scalar.db.io.TextColumn; // 导入TextColumn类,用于表示文本列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类,用于表示时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类,用于表示时间戳列(不带时区)
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类,用于表示带时区的时间戳列
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解,用于抑制静态代码分析警告
import java.sql.ResultSet; // 导入ResultSet接口,表示JDBC查询结果集
import java.sql.SQLException; // 导入SQLException类,表示SQL操作异常
import java.util.HashMap; // 导入HashMap类,用于构建结果映射
import java.util.List; // 导入List接口,用于表示投影列列表
import java.util.Map; // 导入Map接口,用于存储列名到列对象的映射
import java.util.Objects; // 导入Objects类,用于参数非空检查
import javax.annotation.concurrent.ThreadSafe; // 导入ThreadSafe注解,标识该类是线程安全的

@ThreadSafe // 标注该类为线程安全类,可以在多线程环境下安全使用
public class ResultInterpreter { // ResultInterpreter类,负责将JDBC ResultSet转换为ScalarDB Result对象,是JDBC存储模块中的结果解释器,屏蔽不同数据库的数据类型差异

  private final List<String> projections; // 投影列列表,记录需要从ResultSet中提取的列名,如果为空则表示提取所有列
  private final TableMetadata metadata; // 表元数据对象,包含表的schema信息(列名、列类型等),用于确定每列的数据类型和进行类型转换
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象,用于处理不同数据库的方言差异(如日期时间类型的解析)

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于直接暴露可变内部状态的警告,因为List<String>在构造函数中被防御性复制
  public ResultInterpreter( // 构造函数,初始化ResultInterpreter实例
      List<String> projections, TableMetadata metadata, RdbEngineStrategy rdbEngine) { // 接收投影列列表、表元数据和数据库引擎策略三个参数
    this.projections = Objects.requireNonNull(projections); // 保存投影列列表,使用Objects.requireNonNull确保参数不为null
    this.metadata = Objects.requireNonNull(metadata); // 保存表元数据,使用Objects.requireNonNull确保参数不为null,后续用于数据类型判断
    this.rdbEngine = rdbEngine; // 保存数据库引擎策略,用于处理特定数据库的类型转换逻辑
  }

  public Result interpret(ResultSet resultSet) throws SQLException { // 解释ResultSet并转换为Result对象,这是该类的核心方法,负责从JDBC结果集中提取数据并构建ScalarDB Result
    Map<String, Column<?>> ret = new HashMap<>(); // 创建HashMap用于存储列名到列对象的映射,临时存放转换后的列数据
    if (projections.isEmpty()) { // 如果投影列表为空,表示需要提取所有列
      for (String projection : metadata.getColumnNames()) { // 遍历表元数据中的所有列名
        ret.put(projection, convert(projection, resultSet)); // 对每列调用convert方法进行类型转换,并将结果存入ret Map
      }
    } else { // 如果投影列表不为空,表示只需要提取指定的列
      for (String projection : projections) { // 遍历投影列表中的列名
        ret.put(projection, convert(projection, resultSet)); // 对每个投影列调用convert方法进行类型转换,并将结果存入ret Map
      }
    }
    return new ResultImpl(ret, metadata); // 使用转换后的列数据Map和表元数据创建ResultImpl对象并返回
  }

  private Column<?> convert(String name, ResultSet resultSet) throws SQLException { // 将ResultSet中指定列的数据转换为ScalarDB Column对象,根据数据类型进行相应的类型转换和null值处理
    Column<?> ret; // 声明返回的Column对象变量

    DataType dataType = metadata.getColumnDataType(name); // 从表元数据中获取指定列的数据类型,用于确定转换逻辑
    switch (dataType) { // 根据数据类型进行switch分支处理
      case BOOLEAN: // 处理BOOLEAN类型
        ret = BooleanColumn.of(name, resultSet.getBoolean(name)); // 从ResultSet获取布尔值并创建BooleanColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = BooleanColumn.ofNull(name); // 如果是NULL,则创建null值的BooleanColumn对象
        }
        break; // 跳出switch
      case INT: // 处理INT类型
        ret = IntColumn.of(name, resultSet.getInt(name)); // 从ResultSet获取整数值并创建IntColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = IntColumn.ofNull(name); // 如果是NULL,则创建null值的IntColumn对象
        }
        break; // 跳出switch
      case BIGINT: // 处理BIGINT类型
        ret = BigIntColumn.of(name, resultSet.getLong(name)); // 从ResultSet获取长整型值并创建BigIntColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = BigIntColumn.ofNull(name); // 如果是NULL,则创建null值的BigIntColumn对象
        }
        break; // 跳出switch
      case FLOAT: // 处理FLOAT类型
        // To handle Float.MAX_VALUE in MySQL, we need to get the value as double, then cast it to // 为了处理MySQL中的Float.MAX_VALUE,需要先获取为double值,然后强制转换为float,避免精度丢失
        // float
        ret = FloatColumn.of(name, (float) resultSet.getDouble(name)); // 从ResultSet获取双精度浮点值并转换为单精度浮点,创建FloatColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = FloatColumn.ofNull(name); // 如果是NULL,则创建null值的FloatColumn对象
        }
        break; // 跳出switch
      case DOUBLE: // 处理DOUBLE类型
        ret = DoubleColumn.of(name, resultSet.getDouble(name)); // 从ResultSet获取双精度浮点值并创建DoubleColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = DoubleColumn.ofNull(name); // 如果是NULL,则创建null值的DoubleColumn对象
        }
        break; // 跳出switch
      case TEXT: // 处理TEXT类型
        ret = TextColumn.of(name, resultSet.getString(name)); // 从ResultSet获取字符串值并创建TextColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = TextColumn.ofNull(name); // 如果是NULL,则创建null值的TextColumn对象
        }
        break; // 跳出switch
      case BLOB: // 处理BLOB类型
        ret = BlobColumn.of(name, resultSet.getBytes(name)); // 从ResultSet获取字节数组并创建BlobColumn对象
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = BlobColumn.ofNull(name); // 如果是NULL,则创建null值的BlobColumn对象
        }
        break; // 跳出switch
      case DATE: // 处理DATE类型
        ret = rdbEngine.parseDateColumn(resultSet, name); // 使用数据库引擎策略解析日期列,处理不同数据库的日期格式差异
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = DateColumn.ofNull(name); // 如果是NULL,则创建null值的DateColumn对象
        }
        break; // 跳出switch
      case TIME: // 处理TIME类型
        ret = rdbEngine.parseTimeColumn(resultSet, name); // 使用数据库引擎策略解析时间列,处理不同数据库的时间格式差异
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = TimeColumn.ofNull(name); // 如果是NULL,则创建null值的TimeColumn对象
        }
        break; // 跳出switch
      case TIMESTAMP: // 处理TIMESTAMP类型(不带时区)
        ret = rdbEngine.parseTimestampColumn(resultSet, name); // 使用数据库引擎策略解析时间戳列,处理不同数据库的时间戳格式差异
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = TimestampColumn.ofNull(name); // 如果是NULL,则创建null值的TimestampColumn对象
        }
        break; // 跳出switch
      case TIMESTAMPTZ: // 处理TIMESTAMP_TZ类型(带时区)
        ret = rdbEngine.parseTimestampTZColumn(resultSet, name); // 使用数据库引擎策略解析带时区的时间戳列,处理不同数据库的时区表示差异
        if (resultSet.wasNull()) { // 检查刚读取的值是否为SQL NULL
          ret = TimestampTZColumn.ofNull(name); // 如果是NULL,则创建null值的TimestampTZColumn对象
        }
        break; // 跳出switch
      default: // 处理未知的数据类型
        throw new AssertionError(); // 抛出断言错误,表示遇到了未实现的数据类型,这种情况不应该发生
    }
    return ret; // 返回转换后的Column对象
  }
}