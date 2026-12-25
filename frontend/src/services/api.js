import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

api.interceptors.response.use(
  (response) => {
    const body = response.data;
    if (body && typeof body === 'object' && 'success' in body) {
      if (body.success) {
        return body.data;
      }
      return Promise.reject({
        errorCode: body.errorCode || 'INTERNAL_SERVER_ERROR',
        message: body.message || '通信エラーが発生しました。もう一度お試しください。',
        data: body.data ?? null,
        status: response.status,
      });
    }
    return body;
  },
  (error) => {
    if (error.response && error.response.data) {
      const body = error.response.data;
      return Promise.reject({
        errorCode: body.errorCode || 'INTERNAL_SERVER_ERROR',
        message: body.message || '通信エラーが発生しました。もう一度お試しください。',
        data: body.data ?? null,
        status: error.response.status,
      });
    }
    return Promise.reject({
      errorCode: 'INTERNAL_SERVER_ERROR',
      message: '通信エラーが発生しました。もう一度お試しください。',
      data: null,
      status: 0,
    });
  }
);

export default api;
