package com.scalar.db.dataloader.core.dataexport;

import com.scalar.db.api.Scan;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.ScanRange;
import com.scalar.db.io.Key;
import java.util.Collections;
import java.util.List;
import lombok.Builder;
import lombok.Data;

/** Options for a ScalarDB export data operation. */ // ScalarDB数据导出操作的配置选项类，用于封装导出操作所需的所有参数和配置
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制编译器警告：允许同名的不同字段和缺少方法摘要
@Builder(builderMethodName = "hiddenBuilder") // 使用Lombok的Builder注解，指定自定义的builder方法名为hiddenBuilder以避免冲突
@Data // 使用Lombok的Data注解，自动生成getter、setter、equals、hashCode、toString等方法
public class ExportOptions { // 数据导出选项类，提供构建者模式来创建导出配置对象

  private final String namespace; // 要导出的数据所在的命名空间，用于标识ScalarDB中的逻辑数据隔离区域
  private final String tableName; // 要导出的数据表名称，指定从哪个表中读取数据进行导出
  private final Key scanPartitionKey; // 扫描分区键，用于指定导出数据的分区范围，支持按分区键过滤
  private final FileFormat outputFileFormat; // 输出文件格式，指定导出数据的文件类型（如CSV、JSON等）
  private final ScanRange scanRange; // 扫描范围，定义数据扫描的起始和结束边界，用于控制导出的数据范围
  private final int limit; // 导出数据的最大记录数限制，用于控制导出的数据总量，避免导出过多数据
  private final boolean prettyPrintJson; // JSON格式美化标志，当输出格式为JSON时，是否格式化输出以提高可读性

  @Builder.Default private final int dataChunkSize = 200; // 数据块大小，默认为200，用于分批处理数据以提高内存使用效率
  @Builder.Default private final int maxThreadCount = Runtime.getRuntime().availableProcessors(); // 最大线程数，默认为可用处理器核心数，用于并发导出数据以提高性能
  @Builder.Default private final String delimiter = ";"; // CSV文件字段分隔符，默认为分号，用于分隔CSV文件中的各个字段
  @Builder.Default private final boolean excludeHeaderRow = false; // 是否排除标题行，默认为false表示包含标题行，用于控制CSV输出是否包含列名
  @Builder.Default private List<String> projectionColumns = Collections.emptyList(); // 投影列列表，默认为空列表，用于指定只导出特定的列，实现列级别的数据过滤
  private List<Scan.Ordering> sortOrders; // 排序规则列表，用于指定导出数据的排序方式，支持按多个列进行升序或降序排序

  /**
   * Generates and returns an export options builder.
   *
   * @param namespace namespaces for export
   * @param tableName tableName for export
   * @param scanPartitionKey scan partition key for export
   * @param outputFileFormat output file format for export
   * @return a configured export options builder
   */ // 静态构建方法，用于创建ExportOptionsBuilder实例，必须提供核心参数：命名空间、表名、分区键和输出格式
  public static ExportOptionsBuilder builder( // 静态builder方法，返回一个配置好的ExportOptionsBuilder对象，采用构建者模式创建导出选项
      String namespace, String tableName, Key scanPartitionKey, FileFormat outputFileFormat) { // 方法参数：命名空间、表名、扫描分区键、输出文件格式
    return hiddenBuilder() // 调用自定义的hiddenBuilder方法获取builder实例，避免与Lombok自动生成的builder方法冲突
        .namespace(namespace) // 设置导出的命名空间
        .tableName(tableName) // 设置导出的表名
        .scanPartitionKey(scanPartitionKey) // 设置扫描的分区键
        .outputFileFormat(outputFileFormat); // 设置输出文件格式
  }

  /**
   * Explicit builder class declaration required for Javadoc generation.
   *
   * <p>Although Lombok generates this builder class automatically, Javadoc requires an explicit
   * declaration to resolve references in the generated documentation, especially when using a
   * custom builder method name (e.g., {@code hiddenBuilder()}).
   */ // 显式声明的Builder内部类，用于Javadoc文档生成，虽然Lombok会自动生成此类，但显式声明可以确保Javadoc正确解析引用
  public static class ExportOptionsBuilder {} // 空的Builder类声明，实际实现由Lombok注解自动生成，此声明仅用于文档目的
}
