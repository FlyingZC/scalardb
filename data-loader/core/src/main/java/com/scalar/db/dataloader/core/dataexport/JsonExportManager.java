package com.scalar.db.dataloader.core.dataexport;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import java.io.IOException;
import java.io.Writer;

/** Export manager implementation which manages the export task that exports data in JSON format */ // JSON格式导出管理器的实现类，负责管理以JSON格式导出数据的任务
public class JsonExportManager extends ExportManager { // 继承自ExportManager，专门处理JSON格式的数据导出，实现导出流程中的JSON特定逻辑

  /**
   * Constructs a {@code JsonExportManager} for exporting data using a {@link
   * DistributedTransactionManager}.
   *
   * <p>This constructor is used when exporting data in transactional mode, allowing data to be read
   * from ScalarDB within a distributed transaction context and exported in JSON format.
   *
   * @param manager the {@link DistributedTransactionManager} used to read data in transactional
   *     mode
   * @param dao the {@link ScalarDbDao} used to interact with ScalarDB for export operations
   * @param producerTaskFactory the {@link ProducerTaskFactory} used to create producer tasks for
   *     exporting data
   */
  public JsonExportManager( // 构造函数，用于创建JsonExportManager实例，初始化事务管理器、数据访问对象和生产者任务工厂
      DistributedTransactionManager manager, // 分布式事务管理器，用于在事务模式下读取ScalarDB数据
      ScalarDbDao dao, // ScalarDB数据访问对象，封装了与ScalarDB交互的底层操作
      ProducerTaskFactory producerTaskFactory) { // 生产者任务工厂，用于创建生产者任务以处理数据导出
    super(manager, dao, producerTaskFactory); // 调用父类ExportManager的构造函数，初始化基础导出功能
  }

  /**
   * Create and add header part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  @Override
  void processHeader(ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) // 重写父类方法，处理JSON格式导出文件的头部部分，写入JSON数组的开始标记
      throws IOException { // 声明可能抛出IO异常
    writer.write("["); // 向输出流写入JSON数组的开始符号，表示后续数据将作为JSON数组元素输出
  }

  /**
   * Create and add footer part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  @Override
  void processFooter(ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) // 重写父类方法，处理JSON格式导出文件的尾部部分，写入JSON数组的结束标记
      throws IOException { // 声明可能抛出IO异常
    writer.write("]"); // 向输出流写入JSON数组的结束符号，完成JSON数组的闭合
  }
}