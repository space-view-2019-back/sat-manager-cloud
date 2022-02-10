#!/bin/bash
STORE_URL='127.0.0.1:5000/sat-python'
echo $STORE_URL

# sat-python-api
docker build -t $STORE_URL/sat-python-api .
docker tag sat-python-api $STORE_URL/sat-python-api
docker push $STORE_URL/sat-python-api:latest
sleep 5