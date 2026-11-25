import React from 'react';
import { useNavigate } from 'react-router-dom';

const ErrorPage403: React.FC = () => {
  const navigate = useNavigate();
  return (
    <div className="flex flex-col items-center justify-center min-h-screen bg-gray-50 p-4">
      <h1 className="text-4xl font-bold text-red-600 mb-4">403 – Không có quyền</h1>
      <p className="text-lg text-gray-700 mb-6">
        Bạn không có quyền truy cập vào tài nguyên này.
      </p>
      <div className="flex gap-4">
        <button
          onClick={() => navigate(-1)}
          className="px-4 py-2 bg-indigo-600 text-white rounded hover:bg-indigo-700 transition"
        >
          Quay lại
        </button>
        <button
          onClick={() => navigate('/')}
          className="px-4 py-2 bg-gray-300 text-gray-800 rounded hover:bg-gray-400 transition"
        >
          Trang chủ
        </button>
      </div>
    </div>
  );
};

export default ErrorPage403;
