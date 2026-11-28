FROM eclipse-temurin:21-jre
WORKDIR /app
COPY DrivekraftServer.java .
VOLUME /data
EXPOSE 8765
ENV DRIVEKRAFT_DIR=/data
# DRIVEKRAFT_TOKEN must be set: docker run -e DRIVEKRAFT_TOKEN=... -v drivekraft:/data -p 8765:8765 drivekraft-server
CMD ["java", "DrivekraftServer.java"]
