# Builds and tests the mod without installing anything on the host.
# Xvfb and Mesa's software drivers let the client tests run without opening a window.
FROM eclipse-temurin:25-jdk
RUN apt-get update && apt-get install -y --no-install-recommends \
      git xvfb xauth mesa-vulkan-drivers libvulkan1 libgl1 libgl1-mesa-dri libegl1 \
      libasound2t64 libxcursor1 libxi6 libxrandr2 libxss1 libxkbcommon0 libxfixes3 libxext6 libudev1 libdbus-1-3 \
 && rm -rf /var/lib/apt/lists/*
