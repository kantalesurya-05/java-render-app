# 1) Use an official Java image with JDK 17 installed
FROM openjdk:17-slim

# 2) Create a working directory inside the container
WORKDIR /app

# 3) Copy everything from your repo into /app
COPY . /app

# 4) Compile your Java program
RUN javac Main.java

# 5) Command to run your program when the container starts
CMD ["java", "Main"]
