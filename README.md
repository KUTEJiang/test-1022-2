# Spring Boot Photo Upload Download System

A comprehensive enterprise-level photo upload and download system built with Spring Boot, featuring advanced file validation, image processing, and security measures.

## Features

### Core Functionality
- **Single & Multi-file Upload**: Support for uploading single photos or batch uploads
- **Secure File Validation**: Multi-layer security checks including file type, size, and content validation
- **Image Processing**: Automatic thumbnail generation and image optimization
- **Download & Preview**: File download with resume support and thumbnail previews
- **File Management**: Complete CRUD operations for photo metadata

### Security Features
- **File Type Validation**: Extension, MIME type, and magic number verification
- **Content Security**: Deep file content analysis using Apache Tika
- **Access Control**: Role-based permissions and rate limiting
- **XSS Protection**: Comprehensive security headers
- **Anti-hotlinking**: Referer validation and access logging

### Performance Features
- **Async Processing**: Background thumbnail generation and image processing
- **Range Requests**: Support for partial content downloads (HTTP 206)
- **Caching**: HTTP caching for static content
- **Stream Processing**: Memory-efficient file handling
- **Connection Pooling**: Optimized database connections

## Technology Stack

- **Framework**: Spring Boot 3.2.0
- **Java Version**: Java 17+
- **Build Tool**: Maven 3.8+
- **Database**: H2 (in-memory, can be replaced with PostgreSQL/MySQL)
- **Security**: Spring Security 6
- **File Processing**: Apache Tika, Thumbnailator
- **Testing**: JUnit 5, Spring Boot Test

## Environment Requirements

### Development Environment
- **Java**: OpenJDK 17 or Oracle JDK 17+
- **Maven**: Apache Maven 3.8.0+
- **Memory**: 2GB RAM minimum, 4GB recommended
- **Disk Space**: 1GB free space for files and logs

### Production Environment
- **Java**: OpenJDK 17 or Oracle JDK 17+
- **Memory**: 4GB RAM minimum, 8GB recommended
- **Disk Space**: Depends on file storage requirements
- **Network**: High bandwidth for file transfers

## Quick Start

### 1. Clone and Build
```bash
git clone <repository-url>
cd photo-upload-system
mvn clean install
```

### 2. Run the Application
```bash
mvn spring-boot:run
```

The application will start on `http://localhost:8080`

### 3. Access Points
- **API Base URL**: `http://localhost:8080/api/photos`
- **H2 Database Console**: `http://localhost:8080/h2-console`
- **Health Check**: `http://localhost:8080/actuator/health`

## API Documentation

### Authentication
The system uses HTTP Basic Authentication:
- **User**: username: `user`, password: `password` (USER role)
- **Admin**: username: `admin`, password: `admin123` (ADMIN role)

### Upload Endpoints

#### Single File Upload
```http
POST /api/photos/upload
Content-Type: multipart/form-data
Authorization: Basic <credentials>

Parameters:
- file (required): Image file to upload
- category (optional): Category for the photo (default: "default")
```

**Response Example:**
```json
{
  "success": true,
  "message": "Photo uploaded successfully",
  "data": {
    "fileId": "12345-67890-abcdef",
    "fileName": "20241022_143052_a1b2c3d4.jpg",
    "originalName": "vacation-photo.jpg",
    "fileSize": 2048576,
    "uploadTime": "2024-10-22T14:30:52",
    "downloadUrl": "/api/photos/12345-67890-abcdef",
    "previewUrl": "/api/photos/preview/12345-67890-abcdef",
    "category": "vacation",
    "mimeType": "image/jpeg",
    "imageWidth": 1920,
    "imageHeight": 1080,
    "checksum": "md5-hash-value"
  },
  "timestamp": "2024-10-22T14:30:52"
}
```

#### Batch Upload
```http
POST /api/photos/batch-upload
Content-Type: multipart/form-data
Authorization: Basic <credentials>

Parameters:
- files (required): Array of image files
- category (optional): Category for all photos
```

### Download Endpoints

#### Download Original File
```http
GET /api/photos/{fileId}
Authorization: Basic <credentials>

Supports:
- Range requests (HTTP 206 Partial Content)
- Resume downloads
- Content-Disposition headers
```

#### Preview/Thumbnail
```http
GET /api/photos/preview/{fileId}

Features:
- No authentication required
- Returns compressed thumbnail
- Cached responses
```

#### File Information
```http
GET /api/photos/{fileId}/info
Authorization: Basic <credentials>
```

### Management Endpoints

#### List Photos
```http
GET /api/photos
Authorization: Basic <credentials>

Query Parameters:
- page (default: 0): Page number
- size (default: 20): Page size
- category (optional): Filter by category
- keyword (optional): Search in file names
```

#### Update Photo Metadata
```http
PUT /api/photos/{fileId}/metadata
Authorization: Basic <credentials>
Content-Type: application/json

{
  "description": "Updated description",
  "category": "new-category"
}
```

#### Delete Photo
```http
DELETE /api/photos/{fileId}
Authorization: Basic <credentials>
```

#### System Statistics (Admin Only)
```http
GET /api/photos/statistics
Authorization: Basic <admin-credentials>
```

## Configuration

### File Upload Settings
```yaml
file:
  upload:
    path: ./uploads                    # Upload directory
    max-size: 10485760                # 10MB max file size
    max-request-size: 52428800        # 50MB max request size
    allowed-types: jpg,jpeg,png,gif,bmp,webp
    temp-path: ./uploads/temp
  
  preview:
    max-width: 800                    # Thumbnail max width
    max-height: 600                   # Thumbnail max height
    quality: 0.8                      # JPEG quality (0.0-1.0)
  
  cache:
    enable: true                      # Enable HTTP caching
    max-age: 3600                     # Cache duration in seconds
```

### Security Settings
```yaml
spring:
  security:
    user:
      name: admin
      password: admin123
      roles: ADMIN
```

## File Structure

```
uploads/
├── photos/
│   ├── 2024/
│   │   ├── 01/
│   │   │   ├── default/           # Original files by category
│   │   │   └── vacation/
│   │   └── 02/
│   └── thumbnails/                # Generated thumbnails
└── temp/                          # Temporary files
```

## Error Handling

The system provides comprehensive error handling with specific error codes:

| Error Code | HTTP Status | Description |
|------------|-------------|-------------|
| FILE_TYPE_NOT_SUPPORTED | 400 | Unsupported file format |
| FILE_SIZE_EXCEEDED | 413 | File too large |
| FILE_NOT_FOUND | 404 | Requested file not found |
| DUPLICATE_FILE | 409 | File already exists |
| SECURITY_VALIDATION_FAILED | 403 | Security check failed |
| ACCESS_DENIED | 403 | Insufficient permissions |

## Testing

### Run All Tests
```bash
mvn test
```

### Run Specific Test Class
```bash
mvn test -Dtest=PhotoUploadServiceTest
```

### Test Coverage
```bash
mvn clean test jacoco:report
```

## Monitoring and Logging

### Log Files
- **Application Log**: `./logs/photo-system.log`
- **Security Log**: `./logs/security.log`
- **Access Log**: `./logs/access.log`

### Health Check
```bash
curl http://localhost:8080/actuator/health
```

### Metrics
Available at: `http://localhost:8080/actuator/metrics`

## Security Considerations

### File Upload Security
1. **Multi-layer Validation**: File extension, MIME type, and magic number checks
2. **Content Analysis**: Deep file structure validation using Apache Tika
3. **Size Limits**: Configurable file size restrictions
4. **Path Traversal Protection**: Secure file path handling

### Access Control
1. **Authentication**: HTTP Basic Authentication (easily replaceable)
2. **Authorization**: Role-based access control
3. **Rate Limiting**: Suspicious activity detection
4. **Audit Logging**: Comprehensive access logging

### Data Protection
1. **File Integrity**: MD5 checksum validation
2. **Secure Headers**: XSS and clickjacking protection
3. **HTTPS Ready**: SSL/TLS configuration support

## Performance Optimization

### File Processing
- Async thumbnail generation
- Streaming file uploads/downloads
- Memory-efficient processing

### Caching Strategy
- HTTP caching for static content
- Thumbnail caching
- Metadata caching

### Database Optimization
- Indexed queries
- Connection pooling
- Lazy loading for large datasets

## Deployment

### Development Deployment
```bash
mvn spring-boot:run
```

### Production Deployment
```bash
# Build JAR
mvn clean package

# Run with production profile
java -jar target/photo-upload-system-1.0.0.jar --spring.profiles.active=prod
```

### Docker Deployment
```dockerfile
FROM openjdk:17-jre-slim
COPY target/photo-upload-system-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

## Troubleshooting

### Common Issues

1. **File Upload Fails**
   - Check file size limits in configuration
   - Verify file type is in allowed list
   - Check disk space availability

2. **Thumbnail Generation Issues**
   - Ensure ImageIO supports the file format
   - Check memory allocation for large images
   - Verify write permissions in thumbnail directory

3. **Database Connection Issues**
   - Check H2 console accessibility
   - Verify database file permissions
   - Review connection pool settings

### Debug Mode
```bash
java -jar app.jar --logging.level.com.example.photosystem=DEBUG
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Follow coding standards and add tests
4. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Support

For support and questions:
- Check the troubleshooting section
- Review log files for error details
- Create an issue with detailed error information