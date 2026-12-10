# client/Dockerfile (заняття 1.3)
FROM nginx:1.27-alpine

# Наша конфігурація замінює типову
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Лише файли сторінки
COPY index.html /usr/share/nginx/html/index.html
COPY assets /usr/share/nginx/html/assets
