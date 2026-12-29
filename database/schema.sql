-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: mobilehub_qa
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `accountancy_entry`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accountancy_entry` (
  `dtype` varchar(100) NOT NULL,
  `accountancy_entry_id` varchar(255) NOT NULL,
  `date` datetime(6) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `value` varchar(255) DEFAULT NULL,
  `order_id` varchar(255) DEFAULT NULL,
  `payment_method` longblob,
  `user_account_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`accountancy_entry_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `charge_line`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `charge_line` (
  `id` varchar(255) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `price` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `charge_line$attached_charge_line`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `charge_line$attached_charge_line` (
  `id` varchar(255) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `price` varchar(255) DEFAULT NULL,
  `order_line_order_line_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK99o3uqsg1ktayg9rg21tnm94d` (`order_line_order_line_id`),
  CONSTRAINT `FK99o3uqsg1ktayg9rg21tnm94d` FOREIGN KEY (`order_line_order_line_id`) REFERENCES `order_line` (`order_line_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `multi_inventory_item`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `multi_inventory_item` (
  `inventory_item_id` varchar(255) NOT NULL,
  `quantity_amount` decimal(38,2) DEFAULT NULL,
  `quantity_metric` tinyint DEFAULT NULL,
  `product_product_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`inventory_item_id`),
  KEY `FKsid8207tflrwnqffv6988dd6x` (`product_product_id`),
  CONSTRAINT `FKsid8207tflrwnqffv6988dd6x` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`),
  CONSTRAINT `multi_inventory_item_chk_1` CHECK ((`quantity_metric` between 0 and 4))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `order_line`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_line` (
  `order_line_id` varchar(255) NOT NULL,
  `price` varchar(255) DEFAULT NULL,
  `product_id` varchar(255) DEFAULT NULL,
  `product_name` varchar(255) DEFAULT NULL,
  `quantity_amount` decimal(38,2) DEFAULT NULL,
  `quantity_metric` tinyint DEFAULT NULL,
  PRIMARY KEY (`order_line_id`),
  CONSTRAINT `order_line_chk_1` CHECK ((`quantity_metric` between 0 and 4))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `orders`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders` (
  `order_id` varchar(255) NOT NULL,
  `date_created` datetime(6) DEFAULT NULL,
  `order_status` enum('CANCELED','COMPLETED','OPEN','PAID') DEFAULT NULL,
  `payment_method` longblob,
  `user_account_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `orders_attached_charge_lines`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders_attached_charge_lines` (
  `order_order_id` varchar(255) NOT NULL,
  `attached_charge_lines_id` varchar(255) NOT NULL,
  UNIQUE KEY `UKfgrrll9ogoldhg6me5x4khy51` (`attached_charge_lines_id`),
  KEY `FK93k7oj6x5o9tjh5dqip0v9et6` (`order_order_id`),
  CONSTRAINT `FK93k7oj6x5o9tjh5dqip0v9et6` FOREIGN KEY (`order_order_id`) REFERENCES `orders` (`order_id`),
  CONSTRAINT `FKfmnm6hb0hoag62ly5lj8f3wa6` FOREIGN KEY (`attached_charge_lines_id`) REFERENCES `charge_line$attached_charge_line` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `orders_charge_lines`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders_charge_lines` (
  `order_order_id` varchar(255) NOT NULL,
  `charge_lines_id` varchar(255) NOT NULL,
  UNIQUE KEY `UKr28ni4ab3rf8l06on415gyv6s` (`charge_lines_id`),
  KEY `FKq6i6skx649662ot9vqsc54kkn` (`order_order_id`),
  CONSTRAINT `FKq6i6skx649662ot9vqsc54kkn` FOREIGN KEY (`order_order_id`) REFERENCES `orders` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `orders_order_lines`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `orders_order_lines` (
  `order_order_id` varchar(255) NOT NULL,
  `order_lines_order_line_id` varchar(255) NOT NULL,
  UNIQUE KEY `UKbc1q7srr8buptmhf108ksi5em` (`order_lines_order_line_id`),
  KEY `FK41mcwjd7qm1ga2r5k2d3xmp0o` (`order_order_id`),
  CONSTRAINT `FK41mcwjd7qm1ga2r5k2d3xmp0o` FOREIGN KEY (`order_order_id`) REFERENCES `orders` (`order_id`),
  CONSTRAINT `FKgn8792y2lqgjruk87wfuyhfrc` FOREIGN KEY (`order_lines_order_line_id`) REFERENCES `order_line` (`order_line_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `product`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `product` (
  `dtype` varchar(31) NOT NULL,
  `product_id` varchar(255) NOT NULL,
  `metric` tinyint DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `price` varchar(255) DEFAULT NULL,
  `active` bit(1) DEFAULT NULL,
  `brand` varchar(100) DEFAULT NULL,
  `sku` varchar(50) DEFAULT NULL,
  `warranty_months` int DEFAULT NULL,
  PRIMARY KEY (`product_id`),
  UNIQUE KEY `UKq1mafxn973ldq80m1irp3mpvq` (`sku`),
  CONSTRAINT `product_chk_1` CHECK ((`metric` between 0 and 4))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `product_categories`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `product_categories` (
  `product_product_id` varchar(255) NOT NULL,
  `categories` varchar(255) DEFAULT NULL,
  KEY `FK9yholer6jq3w8sp554gtbcjrb` (`product_product_id`),
  CONSTRAINT `FK9yholer6jq3w8sp554gtbcjrb` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sale_request`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sale_request` (
  `id` varchar(255) NOT NULL,
  `actor` varchar(255) DEFAULT NULL,
  `order_id` varchar(255) DEFAULT NULL,
  `quote_fingerprint` varchar(64) DEFAULT NULL,
  `request_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKtgdboiwtat2sbxyunff442utk` (`actor`,`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `stock_receipt`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_receipt` (
  `id` varchar(255) NOT NULL,
  `actor` varchar(255) DEFAULT NULL,
  `product_id` varchar(255) DEFAULT NULL,
  `quantity` bigint NOT NULL,
  `received_at` datetime(6) DEFAULT NULL,
  `sku` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `store_mutex`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `store_mutex` (
  `id` bigint NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `unique_inventory_item`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `unique_inventory_item` (
  `inventory_item_id` varchar(255) NOT NULL,
  `quantity_amount` decimal(38,2) DEFAULT NULL,
  `quantity_metric` tinyint DEFAULT NULL,
  `product_product_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`inventory_item_id`),
  UNIQUE KEY `UKs4da02fkb2oyflooc63b0anwc` (`product_product_id`),
  CONSTRAINT `FK98ikwxxybqva0vv8kl7ala9sl` FOREIGN KEY (`product_product_id`) REFERENCES `product` (`product_id`),
  CONSTRAINT `unique_inventory_item_chk_1` CHECK ((`quantity_metric` between 0 and 4))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_account`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_account` (
  `user_account_id` varchar(255) NOT NULL,
  `email` varchar(255) DEFAULT NULL,
  `enabled` bit(1) NOT NULL,
  `firstname` varchar(255) DEFAULT NULL,
  `lastname` varchar(255) DEFAULT NULL,
  `value` varchar(255) DEFAULT NULL,
  `username` varchar(255) NOT NULL,
  PRIMARY KEY (`user_account_id`),
  UNIQUE KEY `UKcastjbvpeeus0r8lbpehiu0e4` (`username`),
  UNIQUE KEY `UKhl02wv5hym99ys465woijmfib` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_account_roles`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_account_roles` (
  `user_account_user_account_id` varchar(255) NOT NULL,
  `name` varchar(255) DEFAULT NULL,
  KEY `FK80tyn045qlrvvw6vwsadn41vp` (`user_account_user_account_id`),
  CONSTRAINT `FK80tyn045qlrvvw6vwsadn41vp` FOREIGN KEY (`user_account_user_account_id`) REFERENCES `user_account` (`user_account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-29 23:25:20
