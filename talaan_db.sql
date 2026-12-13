-- MariaDB dump 10.19  Distrib 10.4.32-MariaDB, for Win64 (AMD64)
--
-- Host: localhost    Database: talaan_db
-- ------------------------------------------------------
-- Server version	10.4.32-MariaDB

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `borrowers`
--

DROP TABLE IF EXISTS `borrowers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `borrowers` (
  `borrower_id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) NOT NULL,
  `full_name` varchar(100) NOT NULL,
  `contact_number` varchar(20) DEFAULT NULL,
  `address` text DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  `barangay` varchar(100) DEFAULT NULL,
  `is_archived` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`borrower_id`),
  KEY `idx_borrowers_user_id` (`user_id`),
  CONSTRAINT `fk_borrowers_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `borrowers`
--

LOCK TABLES `borrowers` WRITE;
/*!40000 ALTER TABLE `borrowers` DISABLE KEYS */;
INSERT INTO `borrowers` VALUES (1,1,'Marco Villanueva','09174821930',NULL,'2026-12-13 01:18:33','Buhangin',0),(2,1,'Clarissa Bautista','09286154402',NULL,'2026-12-13 01:19:39','Talomo',0),(3,1,'Jerome  Navarro','09953048871',NULL,'2026-12-13 01:20:32','Agdao',0),(4,1,'Teresita Mendoza','09087712564',NULL,'2026-12-13 01:21:12','Matina Crossing',0),(5,1,'Paolo Aquino','09668493120',NULL,'2026-12-13 01:21:47','Toril',1),(6,2,'Camille Soriano','09195287341',NULL,'2026-12-13 01:27:18','Obrero',0);
/*!40000 ALTER TABLE `borrowers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `installments`
--

DROP TABLE IF EXISTS `installments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `installments` (
  `installment_id` int(11) NOT NULL AUTO_INCREMENT,
  `loan_id` int(11) NOT NULL,
  `due_date` date NOT NULL,
  `amount_due` decimal(12,2) NOT NULL,
  `amount_paid` decimal(12,2) DEFAULT 0.00,
  `status` varchar(20) DEFAULT 'UNPAID',
  PRIMARY KEY (`installment_id`),
  KEY `loan_id` (`loan_id`),
  CONSTRAINT `installments_ibfk_1` FOREIGN KEY (`loan_id`) REFERENCES `loans` (`loan_id`)
) ENGINE=InnoDB AUTO_INCREMENT=40 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `installments`
--

LOCK TABLES `installments` WRITE;
/*!40000 ALTER TABLE `installments` DISABLE KEYS */;
INSERT INTO `installments` VALUES (1,1,'2026-12-13',550.00,550.00,'PAID'),(2,1,'2026-12-14',550.00,550.00,'PAID'),(3,1,'2026-12-15',550.00,550.00,'PAID'),(4,1,'2026-12-16',550.00,550.00,'PAID'),(5,1,'2026-12-17',550.00,550.00,'PAID'),(6,1,'2026-12-18',550.00,550.00,'PAID'),(7,1,'2026-12-19',550.00,550.00,'PAID'),(8,1,'2026-12-20',550.00,550.00,'PAID'),(9,1,'2026-12-21',550.00,550.00,'PAID'),(10,1,'2026-12-22',550.00,50.00,'PARTIAL'),(11,2,'2026-11-13',2160.00,0.00,'UNPAID'),(12,2,'2026-11-20',2160.00,0.00,'UNPAID'),(13,2,'2026-11-27',2160.00,0.00,'UNPAID'),(14,2,'2026-12-04',2160.00,0.00,'UNPAID'),(15,2,'2026-12-11',2160.00,0.00,'UNPAID'),(16,2,'2026-12-18',2160.00,0.00,'UNPAID'),(17,3,'2026-12-01',4200.00,4200.00,'PAID'),(18,3,'2026-12-16',4200.00,4200.00,'PAID'),(19,3,'2026-12-31',4200.00,4200.00,'PAID'),(20,3,'2027-01-15',4200.00,4200.00,'PAID'),(21,4,'2026-08-13',4200.00,0.00,'UNPAID'),(22,4,'2026-09-13',4200.00,0.00,'UNPAID'),(23,4,'2026-10-13',4200.00,0.00,'UNPAID'),(24,4,'2026-11-13',4200.00,0.00,'UNPAID'),(25,4,'2026-12-13',4200.00,0.00,'UNPAID'),(26,5,'2026-12-13',1100.00,1100.00,'PAID'),(27,5,'2026-12-20',1100.00,1100.00,'PAID'),(28,5,'2026-12-27',1100.00,1100.00,'PAID'),(29,5,'2027-01-03',1100.00,1100.00,'PAID'),(30,5,'2027-01-10',1100.00,1100.00,'PAID'),(31,5,'2027-01-17',1100.00,1100.00,'PAID'),(32,5,'2027-01-24',1100.00,1100.00,'PAID'),(33,5,'2027-01-31',1100.00,1100.00,'PAID'),(34,6,'2026-12-13',1100.00,0.00,'UNPAID'),(35,6,'2026-12-20',1100.00,0.00,'UNPAID'),(36,6,'2026-12-27',1100.00,0.00,'UNPAID'),(37,6,'2027-01-03',1100.00,0.00,'UNPAID'),(38,6,'2027-01-10',1100.00,0.00,'UNPAID'),(39,6,'2027-01-17',1100.00,0.00,'UNPAID');
/*!40000 ALTER TABLE `installments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `loans`
--

DROP TABLE IF EXISTS `loans`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `loans` (
  `loan_id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) NOT NULL,
  `borrower_id` int(11) NOT NULL,
  `principal` decimal(12,2) NOT NULL,
  `interest_rate` decimal(5,2) DEFAULT 0.00,
  `total_amount` decimal(12,2) NOT NULL,
  `loan_date` date NOT NULL,
  `due_date` date DEFAULT NULL,
  `payment_frequency` varchar(20) DEFAULT NULL,
  `status` varchar(20) DEFAULT 'ACTIVE',
  `is_archived` tinyint(1) DEFAULT 0,
  `num_payments` int(11) NOT NULL,
  `archived_at` datetime DEFAULT NULL,
  PRIMARY KEY (`loan_id`),
  KEY `borrower_id` (`borrower_id`),
  KEY `idx_loans_user_id` (`user_id`),
  CONSTRAINT `fk_loans_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `loans_ibfk_1` FOREIGN KEY (`borrower_id`) REFERENCES `borrowers` (`borrower_id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `loans`
--

LOCK TABLES `loans` WRITE;
/*!40000 ALTER TABLE `loans` DISABLE KEYS */;
INSERT INTO `loans` VALUES (1,1,1,5000.00,10.00,5500.00,'2026-12-13','2026-12-22','daily','ACTIVE',0,10,NULL),(2,1,2,12000.00,8.00,12960.00,'2026-11-13','2026-12-18','weekly','ACTIVE',0,6,NULL),(3,1,3,15000.00,12.00,16800.00,'2026-12-01','2027-01-15','fortnightly','CLOSED',0,4,NULL),(4,1,4,20000.00,5.00,21000.00,'2026-08-13','2026-12-13','monthly','ACTIVE',0,5,NULL),(5,1,5,8000.00,10.00,8800.00,'2026-12-13','2027-01-31','weekly','CLOSED',1,8,'2026-12-13 09:24:03'),(6,2,6,6000.00,10.00,6600.00,'2026-12-13','2027-01-17','weekly','ACTIVE',0,6,NULL);
/*!40000 ALTER TABLE `loans` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_allocations`
--

DROP TABLE IF EXISTS `payment_allocations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `payment_allocations` (
  `allocation_id` int(11) NOT NULL AUTO_INCREMENT,
  `payment_id` int(11) NOT NULL,
  `installment_id` int(11) NOT NULL,
  `amount_allocated` decimal(12,2) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`allocation_id`),
  UNIQUE KEY `uq_payment_installment` (`payment_id`,`installment_id`),
  KEY `idx_allocations_installment` (`installment_id`),
  CONSTRAINT `fk_allocations_installment` FOREIGN KEY (`installment_id`) REFERENCES `installments` (`installment_id`) ON UPDATE CASCADE,
  CONSTRAINT `fk_allocations_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`payment_id`) ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_allocations`
--

LOCK TABLES `payment_allocations` WRITE;
/*!40000 ALTER TABLE `payment_allocations` DISABLE KEYS */;
INSERT INTO `payment_allocations` VALUES (1,1,1,550.00,'2026-12-13 01:23:01'),(2,1,2,550.00,'2026-12-13 01:23:01'),(3,1,3,550.00,'2026-12-13 01:23:01'),(4,1,4,550.00,'2026-12-13 01:23:01'),(5,1,5,550.00,'2026-12-13 01:23:01'),(6,1,6,550.00,'2026-12-13 01:23:01'),(7,1,7,550.00,'2026-12-13 01:23:01'),(8,1,8,550.00,'2026-12-13 01:23:01'),(9,1,9,550.00,'2026-12-13 01:23:01'),(10,1,10,50.00,'2026-12-13 01:23:01'),(11,2,26,1100.00,'2026-12-13 01:23:36'),(12,2,27,1100.00,'2026-12-13 01:23:36'),(13,2,28,1100.00,'2026-12-13 01:23:36'),(14,2,29,1100.00,'2026-12-13 01:23:36'),(15,2,30,1100.00,'2026-12-13 01:23:36'),(16,2,31,1100.00,'2026-12-13 01:23:36'),(17,2,32,1100.00,'2026-12-13 01:23:36'),(18,2,33,1100.00,'2026-12-13 01:23:36'),(19,3,17,4200.00,'2026-12-13 01:24:17'),(20,4,18,4200.00,'2026-12-13 01:24:29'),(21,5,19,4200.00,'2026-12-13 01:24:42'),(22,6,20,4200.00,'2026-12-13 01:25:03');
/*!40000 ALTER TABLE `payment_allocations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payments`
--

DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `payments` (
  `payment_id` int(11) NOT NULL AUTO_INCREMENT,
  `amount` decimal(12,2) NOT NULL,
  `payment_date` datetime DEFAULT current_timestamp(),
  `remarks` text DEFAULT NULL,
  `loan_id` int(11) NOT NULL,
  `balance_after` decimal(12,2) NOT NULL,
  PRIMARY KEY (`payment_id`),
  KEY `fk_payments_loan` (`loan_id`),
  CONSTRAINT `fk_payments_loan` FOREIGN KEY (`loan_id`) REFERENCES `loans` (`loan_id`) ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
INSERT INTO `payments` VALUES (1,5000.00,'2026-12-13 09:23:01','cash',1,500.00),(2,8800.00,'2026-12-13 09:23:36','cash',5,0.00),(3,4200.00,'2026-12-13 09:24:17','cash',3,12600.00),(4,4200.00,'2026-12-13 09:24:28','cash',3,8400.00),(5,4200.00,'2026-12-13 09:24:42','cash',3,4200.00),(6,4200.00,'2026-12-13 09:25:03','gcash',3,0.00);
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `users` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` varchar(20) DEFAULT 'ADMIN',
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  UNIQUE KEY `uq_users_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'admin','$2a$10$S3B2Oy0Jvszx6Z02LBEDjuMEli4CPK4lXXRv48Cy4udQUSmDggBbu','ADMIN'),(2,'yhenna','$2a$10$U7iKE.I6RzWgM9jVPcCBieHBhGXat5oEAILQZ/U/incopKra0ixjC','ADMIN');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'talaan_db'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-13 10:04:34
